package com.chillpod.api.mqtt

import com.chillpod.api.command.CommandType
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

@Component
class MqttPublisher(
    private val connection: MqttConnection,
    private val mapper: ObjectMapper,
) {
    private val log = LoggerFactory.getLogger(MqttPublisher::class.java)
    private val lastRevision = ConcurrentHashMap<UUID, Long>()

    fun publishCommand(locId: UUID, commandId: UUID, boxId: UUID, type: CommandType): CompletableFuture<Unit> {
        val now = nowSeconds()
        val message = CommandMsg(
            commandId = commandId,
            boxId = boxId,
            type = type,
            issuedAt = now,
            expiresAt = now.plusSeconds(COMMAND_TTL_SECONDS),
        )
        return send(Topics.command(locId), message, retain = false)
    }

    @Synchronized
    fun publishConfig(locId: UUID, boxes: List<BoxFlagMsg>, pins: List<PinMsg>): CompletableFuture<Unit> {
        val revision = lastRevision.merge(locId, System.currentTimeMillis()) { last, candidate ->
            maxOf(candidate, last + 1)
        }!!
        val message = ConfigMsg(
            generatedAt = nowSeconds(),
            revision = revision,
            box = boxes,
            pin = pins,
        )
        return send(Topics.config(locId), message, retain = true)
    }

    fun publishPing(locId: UUID, pingId: UUID): CompletableFuture<Unit> =
        send(Topics.ping(locId), PingMsg(pingId = pingId, ts = nowSeconds()), retain = false)

    private fun send(topic: String, message: Any, retain: Boolean): CompletableFuture<Unit> {
        val payload = mapper.writeValueAsBytes(message)
        log.debug("mqtt publish topic {} bytes {}", topic, payload.size)
        return connection.publish(topic, payload, retain)
    }

    private fun nowSeconds(): Instant = Instant.now().truncatedTo(ChronoUnit.SECONDS)

    private companion object {
        const val COMMAND_TTL_SECONDS = 10L
    }
}
