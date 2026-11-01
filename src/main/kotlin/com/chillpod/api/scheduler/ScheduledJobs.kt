package com.chillpod.api.scheduler

import com.chillpod.api.booking.ACTIVE_BOOKING_STATUSES
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.booking.BookingStateMachine
import com.chillpod.api.booking.ENDABLE_BOOKING_STATUSES
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.BoxSampleRepository
import com.chillpod.api.box.BoxStatusService
import com.chillpod.api.box.LatencySampleRepository
import com.chillpod.api.pin.PinService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.Instant

@Component
class ScheduledJobs(
    private val bookings: BookingRepository,
    private val stateMachine: BookingStateMachine,
    private val pins: PinService,
    private val status: BoxStatusService,
    private val registry: BoxRuntimeRegistry,
    private val boxSamples: BoxSampleRepository,
    private val latencySamples: LatencySampleRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Volatile
    private var lastBoundaryCheck: Instant = clock.instant()

    @Scheduled(fixedDelay = 5000, initialDelay = 10_000)
    fun republishAtBoundaries() {
        val now = clock.instant()
        bookings.findLocationIdsWithBoundaryBetween(ACTIVE_BOOKING_STATUSES, lastBoundaryCheck, now)
            .forEach { pins.requestRepublish(it) }
        lastBoundaryCheck = now
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 10_000)
    fun endBookings() {
        bookings.findEndedIds(ENDABLE_BOOKING_STATUSES, clock.instant()).forEach { id ->
            try {
                stateMachine.onEnd(id)
            } catch (e: Exception) {
                log.warn("onEnd failed for {}", id, e)
            }
        }
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 10_000)
    fun detectOffline() {
        registry.staleLocations(clock.instant(), STALE_AFTER).forEach { id ->
            try {
                status.markOffline(id)
            } catch (e: Exception) {
                log.warn("markOffline failed for {}", id, e)
            }
        }
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "UTC")
    fun purgeSamples() {
        val now = clock.instant()
        val boxes = boxSamples.deleteOlderThan(now.minus(BOX_SAMPLE_RETENTION))
        val latency = latencySamples.deleteOlderThan(now.minus(LATENCY_RETENTION))
        if (boxes > 0 || latency > 0) log.info("purged {} box samples and {} latency samples", boxes, latency)
    }

    private companion object {
        val STALE_AFTER: Duration = Duration.ofSeconds(15)
        val BOX_SAMPLE_RETENTION: Duration = Duration.ofDays(30)
        val LATENCY_RETENTION: Duration = Duration.ofDays(7)
    }
}