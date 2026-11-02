package com.chillpod.api.box

import com.chillpod.api.mqtt.MqttPublisher
import com.chillpod.api.mqtt.PongReceived
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock
import java.util.*
import java.util.concurrent.ConcurrentHashMap

@Component
class LatencyService(
    private val registry: BoxRuntimeRegistry,
    private val publisher: MqttPublisher,
    private val samples: LatencySampleRepository,
    private val clock: Clock,
) {
    private class Pending(val locationId: UUID, val startNanos: Long)

    private val log = LoggerFactory.getLogger(javaClass)
    private val pending = ConcurrentHashMap<UUID, Pending>()

    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    fun ping() {
        val now = System.nanoTime()
        pending.entries.removeIf { now - it.value.startNanos > EXPIRY_NANOS }
        registry.onlineLocationIds().forEach { locId ->
            val pingId = UUID.randomUUID()
            pending[pingId] = Pending(locId, System.nanoTime())
            try {
                publisher.publishPing(locId, pingId).whenComplete { _, error ->
                    if (error != null) pending.remove(pingId)
                }
            } catch (e: Exception) {
                pending.remove(pingId)
                log.warn("ping failed for {}", locId, e)
            }
        }
    }

    @EventListener
    fun onPong(e: PongReceived) {
        val entry = pending.remove(e.pingId) ?: return
        if (entry.locationId != e.locId) return
        val rttMs = ((System.nanoTime() - entry.startNanos) / 1_000_000).toInt()
        samples.save(LatencySample(e.locId, clock.instant(), rttMs))
    }

    private companion object {
        const val EXPIRY_NANOS = 10_000_000_000L
    }
}