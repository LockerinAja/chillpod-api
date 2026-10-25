package com.chillpod.api.mqtt

import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException

@Component
class MqttDispatcher(
    private val mapper: ObjectMapper,
    private val knownIds: KnownIds,
    private val events: ApplicationEventPublisher,
    private val lanes: MqttLanes,
) {
    private val log = LoggerFactory.getLogger(MqttDispatcher::class.java)
    private val lastWarned = ConcurrentHashMap<String, Long>()

    private val seenEvents = object : LinkedHashMap<UUID, Boolean>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<UUID, Boolean>): Boolean =
            size > SEEN_EVENTS_MAX
    }

    fun accept(topic: String, payload: ByteArray) {
        val parsed = InboundTopic.parse(topic)
        if (parsed == null) {
            warnLimited("topic", "dropped message on unrecognized topic")
            return
        }
        val lane = if (parsed is InboundTopic.Reading) lanes.readings else lanes.events
        try {
            lane.execute { process(parsed, payload) }
        } catch (e: RejectedExecutionException) {
            log.debug("mqtt lane closed, message dropped")
        }
    }

    private fun process(topic: InboundTopic, payload: ByteArray) {
        try {
            when (topic) {
                is InboundTopic.Status -> onStatus(topic, payload)
                is InboundTopic.Reading -> onReading(topic, payload)
                is InboundTopic.BoxEvent -> onBoxEvent(topic, payload)
                is InboundTopic.LocationEvent -> onLocationEvent(topic, payload)
                is InboundTopic.CommandResult -> onCommandResult(topic, payload)
                is InboundTopic.Pong -> onPong(topic, payload)
            }
        } catch (e: Exception) {
            log.error("mqtt handler failed for location {}", topic.locId, e)
        }
    }

    private fun onStatus(topic: InboundTopic.Status, payload: ByteArray) {
        val msg = decode(topic, payload, StatusMsg::class.java) ?: return
        if (!known(topic.locId)) return
        val online = when (msg.state) {
            "online" -> true
            "offline" -> false
            else -> {
                warnLimited("state", "dropped status with unknown state")
                return
            }
        }
        events.publishEvent(DeviceStatusReceived(topic.locId, online, msg.ts ?: Instant.now()))
    }

    private fun onReading(topic: InboundTopic.Reading, payload: ByteArray) {
        val msg = decode(topic, payload, ReadingMsg::class.java) ?: return
        if (!known(topic.locId, topic.boxId)) return
        events.publishEvent(ReadingReceived(topic.locId, topic.boxId, msg))
    }

    private fun onBoxEvent(topic: InboundTopic.BoxEvent, payload: ByteArray) {
        val msg = decode(topic, payload, EventMsg::class.java) ?: return
        if (!known(topic.locId, topic.boxId)) return
        val type = eventType(msg) ?: return
        if (!firstSeen(msg.eventId)) return
        events.publishEvent(
            BoxEventReceived(topic.locId, topic.boxId, msg.eventId, type, msg.ts, msg.queued, msg.data),
        )
    }

    private fun onLocationEvent(topic: InboundTopic.LocationEvent, payload: ByteArray) {
        val msg = decode(topic, payload, EventMsg::class.java) ?: return
        if (!known(topic.locId)) return
        val type = eventType(msg) ?: return
        if (!firstSeen(msg.eventId)) return
        events.publishEvent(
            LocationEventReceived(topic.locId, msg.eventId, type, msg.ts, msg.queued, msg.data),
        )
    }

    private fun onCommandResult(topic: InboundTopic.CommandResult, payload: ByteArray) {
        val msg = decode(topic, payload, CommandResultMsg::class.java) ?: return
        if (!known(topic.locId, msg.boxId)) return
        events.publishEvent(
            CommandResultReceived(topic.locId, msg.boxId, msg.commandId, msg.ok, msg.error, msg.ts),
        )
    }

    private fun onPong(topic: InboundTopic.Pong, payload: ByteArray) {
        val msg = decode(topic, payload, PongMsg::class.java) ?: return
        if (!known(topic.locId)) return
        events.publishEvent(PongReceived(topic.locId, msg.pingId, msg.ts))
    }

    private fun <T : InboundMsg> decode(topic: InboundTopic, payload: ByteArray, type: Class<T>): T? {
        val msg = try {
            mapper.readValue(payload, type)
        } catch (e: Exception) {
            warnLimited("malformed", "dropped malformed message for location ${topic.locId}")
            return null
        }
        if (msg.v != CONTRACT_VERSION) {
            warnLimited("version", "dropped message with unsupported version ${msg.v}")
            return null
        }
        return msg
    }

    private fun known(locId: UUID, boxId: UUID? = null): Boolean {
        if (knownIds.isKnown(locId, boxId)) return true
        warnLimited("unknownid", "dropped message for unknown location or box")
        return false
    }

    private fun eventType(msg: EventMsg): DeviceEventType? {
        val type = DeviceEventType.fromWire(msg.type)
        if (type == DeviceEventType.UNKNOWN) {
            warnLimited("eventtype", "dropped event with unknown type ${msg.type}")
            return null
        }
        return type
    }

    private fun firstSeen(eventId: UUID): Boolean = seenEvents.put(eventId, true) == null

    private fun warnLimited(key: String, message: String) {
        val now = System.currentTimeMillis()
        val last = lastWarned[key]
        if (last == null || now - last >= WARN_INTERVAL_MS) {
            lastWarned[key] = now
            log.warn(message)
        }
    }

    private companion object {
        const val SEEN_EVENTS_MAX = 1000
        const val WARN_INTERVAL_MS = 60_000L
    }
}
