package com.chillpod.api.command

import com.chillpod.api.booking.BookingMode
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.box.BoxAdminState
import com.chillpod.api.box.BoxRepository
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.common.LocationLocks
import com.chillpod.api.mqtt.CommandResultReceived
import com.chillpod.api.pin.PinService
import com.chillpod.api.stream.CommandResultEvent
import com.chillpod.api.stream.StreamHub
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Duration
import java.util.*

@Component
class CommandResultHandler(
    private val logs: CommandLogRepository,
    private val boxes: BoxRepository,
    private val bookings: BookingRepository,
    private val registry: BoxRuntimeRegistry,
    private val pins: PinService,
    private val hub: StreamHub,
    private val locks: LocationLocks,
    private val tx: TransactionTemplate,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @EventListener
    fun onResult(e: CommandResultReceived) = complete(e.commandId, e.ok, e.error, e.locId)

    @Scheduled(fixedDelay = 1000, initialDelay = 10_000)
    fun sweep() {
        logs.findAllByStateAndCreatedAtBefore(CommandState.PENDING, clock.instant().minus(TIMEOUT)).forEach {
            try {
                complete(it.id!!, false, "timeout")
            } catch (e: Exception) {
                log.warn("command timeout failed for {}", it.id, e)
            }
        }
    }

    fun complete(commandId: UUID, ok: Boolean, error: String?, expectedLocationId: UUID? = null) {
        val locationId = logs.findById(commandId).orElse(null)?.locationId ?: return
        if (expectedLocationId != null && expectedLocationId != locationId) return
        val done = locks.withLock(locationId) { tx.execute { finish(commandId, ok, error) } } ?: return
        hub.sendToUser(
            done.userId,
            "command_result",
            CommandResultEvent(done.id!!, done.type, done.boxId, done.state, done.error, done.completedAt!!),
        )
    }

    private fun finish(commandId: UUID, ok: Boolean, error: String?): CommandLog? {
        val entry = logs.findById(commandId).orElse(null) ?: return null
        if (entry.state != CommandState.PENDING) return null
        entry.state = if (ok) CommandState.SUCCESS else CommandState.FAILED
        entry.error = if (ok) null else error ?: "failed"
        entry.completedAt = clock.instant()
        if (ok) apply(entry)
        return entry
    }

    private fun apply(entry: CommandLog) {
        when (entry.type) {
            CommandType.DEACTIVATE -> setAdminState(entry.boxId, BoxAdminState.DEACTIVATED)
            CommandType.ACTIVATE -> setAdminState(entry.boxId, BoxAdminState.AVAILABLE)
            CommandType.MAINTENANCE_ON -> setAdminState(entry.boxId, BoxAdminState.MAINTENANCE)
            CommandType.MAINTENANCE_OFF -> boxes.findById(entry.boxId).ifPresent {
                if (it.adminState == BoxAdminState.MAINTENANCE) it.adminState = BoxAdminState.AVAILABLE
            }

            CommandType.COOLER_OFF -> setCoolerSuppressed(entry, true)
            CommandType.COOLER_ON -> setCoolerSuppressed(entry, false)
            CommandType.UNLOCK, CommandType.RESET -> return
        }
        pins.requestRepublish(entry.locationId)
    }

    private fun setAdminState(boxId: UUID, state: BoxAdminState) {
        boxes.findById(boxId).ifPresent { it.adminState = state }
    }

    private fun setCoolerSuppressed(entry: CommandLog, suppressed: Boolean) {
        val bookingId = registry.view(entry.locationId, entry.boxId)?.currentBookingId ?: return
        bookings.findById(bookingId).ifPresent {
            if (it.mode == BookingMode.COOLING) it.coolerSuppressed = suppressed
        }
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(10)
    }
}