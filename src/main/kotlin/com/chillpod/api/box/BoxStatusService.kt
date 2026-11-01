package com.chillpod.api.box

import com.chillpod.api.booking.ACTIVE_BOOKING_STATUSES
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.common.LocationLocks
import com.chillpod.api.common.Notification
import com.chillpod.api.common.NotificationType
import com.chillpod.api.pin.ConfigChanged
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.time.Clock
import java.util.*

@Service
class BoxStatusService(
    private val registry: BoxRuntimeRegistry,
    private val boxRepository: BoxRepository,
    private val bookingRepository: BookingRepository,
    private val locks: LocationLocks,
    private val events: ApplicationEventPublisher,
    private val clock: Clock,
) {
    fun markOnline(locId: UUID) {
        locks.withLock(locId) {
            val loc = registry.location(locId)
            loc.lastSeen = clock.instant()
            if (!loc.online) {
                loc.online = true
                refresh(loc)
            }
        }
    }

    fun markOffline(locId: UUID) {
        locks.withLock(locId) {
            val loc = registry.location(locId)
            if (!loc.online) return@withLock
            loc.online = false
            refresh(loc)
            loc.partnerUserId?.let {
                events.publishEvent(
                    Notification(it, NotificationType.BOX_OFFLINE, locId, null, null, clock.instant()),
                )
            }
        }
    }

    fun refreshLocation(locId: UUID) {
        locks.withLock(locId) { refresh(registry.location(locId)) }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun onConfigChanged(e: ConfigChanged) = refreshLocation(e.locationId)

    private fun refresh(loc: BoxRuntimeRegistry.LocationRuntime) {
        val now = clock.instant()
        val bookings = bookingRepository.findAllByLocationIdAndStatusIn(loc.id, ACTIVE_BOOKING_STATUSES)
            .filter { !it.startTime.isAfter(now) }
            .groupBy { it.boxId }
        boxRepository.findAllByLocationId(loc.id).forEach { box ->
            val rt = registry.box(loc.id, box.id!!) ?: return@forEach
            rt.adminState = box.adminState
            val active = bookings[box.id]?.maxByOrNull { it.startTime }
            rt.currentBookingId = active?.id
            val new = BoxStatusCalculator.compute(box.adminState, loc.online, active != null, rt.objectPresent)
            val old = rt.status
            if (new != old) {
                rt.status = new
                events.publishEvent(BoxStatusChanged(loc.id, box.id!!, old, new, now))
            }
        }
    }
}