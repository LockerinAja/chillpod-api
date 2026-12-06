package com.chillpod.api.booking

import com.chillpod.api.box.BoxRuntime
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.BoxStatusService
import com.chillpod.api.common.LocationLocks
import com.chillpod.api.common.Notification
import com.chillpod.api.common.NotificationType
import com.chillpod.api.pin.ConfigChanged
import com.chillpod.api.pin.PinRepository
import com.chillpod.api.pin.PinService
import com.chillpod.api.pin.PinType
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.*

val ACTIVE_BOOKING_STATUSES = setOf(
    BookingStatus.BOOKED, BookingStatus.IN_USE, BookingStatus.DELIVERED,
    BookingStatus.PICKED_UP, BookingStatus.OVERDUE,
)
val ENDABLE_BOOKING_STATUSES = setOf(
    BookingStatus.BOOKED, BookingStatus.IN_USE, BookingStatus.DELIVERED, BookingStatus.PICKED_UP,
)

data class BookingStatusChanged(
    val bookingId: UUID,
    val boxId: UUID,
    val locationId: UUID,
    val userId: UUID,
    val oldStatus: BookingStatus,
    val newStatus: BookingStatus,
    val ts: Instant,
)

@Service
class BookingStateMachine(
    private val registry: BoxRuntimeRegistry,
    private val status: BoxStatusService,
    private val bookingRepository: BookingRepository,
    private val pinRepository: PinRepository,
    private val pinService: PinService,
    private val locks: LocationLocks,
    private val events: ApplicationEventPublisher,
    private val clock: Clock,
    private val tx: TransactionTemplate,
) {
    fun onPinUsed(locId: UUID, boxId: UUID, pinId: UUID?, ts: Instant) {
        locks.withLock(locId) {
            val pin = pinId?.let { pinRepository.findById(it).orElse(null) } ?: return@withLock
            if (pin.type != PinType.DELIVERY || pin.locationId != locId || pin.boxId != boxId) return@withLock
            val firstUse = pin.usedAt == null
            val revoked = pin.revokedAt != null
            pinService.markUsed(pin.id!!, ts)
            if (!firstUse || revoked) return@withLock
            val rt = registry.box(locId, boxId) ?: return@withLock
            val booking = bookingAt(boxId, ts) ?: return@withLock
            track(rt, booking)
            rt.deliveryOpenedAt = ts
        }
    }

    fun onObjectAppeared(locId: UUID, boxId: UUID, ts: Instant) {
        locks.withLock(locId) {
            val rt = registry.box(locId, boxId) ?: return@withLock
            rt.setObject(true, ts)
            val booking = bookingAt(boxId, ts)
            if (booking != null) {
                track(rt, booking)
                val opened = rt.deliveryOpenedAt
                val delivery = opened != null && Duration.between(opened, ts) <= DELIVERY_WINDOW
                if (delivery) {
                    if (transition(
                            booking,
                            setOf(BookingStatus.BOOKED, BookingStatus.IN_USE),
                            BookingStatus.DELIVERED,
                            ts
                        )
                    ) {
                        rt.deliveredAt = ts
                        rt.deliveryOpenedAt = null
                        rt.doorOpenedSinceDelivery = false
                        notify(booking.userId, NotificationType.DELIVERY_DETECTED, booking, ts)
                    }
                } else {
                    transition(booking, setOf(BookingStatus.BOOKED), BookingStatus.IN_USE, ts)
                }
            }
            status.refreshLocation(locId)
        }
    }

    fun onObjectRemoved(locId: UUID, boxId: UUID, ts: Instant) {
        locks.withLock(locId) {
            val rt = registry.box(locId, boxId) ?: return@withLock
            rt.setObject(false, ts)
            val booking = bookingAt(boxId, ts)
            if (booking != null) {
                track(rt, booking)
                transition(booking, setOf(BookingStatus.IN_USE), BookingStatus.BOOKED, ts)
                completeIfCleared(rt, booking, ts)
            }
            status.refreshLocation(locId)
        }
    }

    fun onDoorOpened(locId: UUID, boxId: UUID, ts: Instant) {
        locks.withLock(locId) {
            val rt = registry.box(locId, boxId) ?: return@withLock
            rt.setDoor(true, ts)
            val booking = bookingAt(boxId, ts) ?: return@withLock
            track(rt, booking)
            val deliveredAt = rt.deliveredAt
            if (booking.status == BookingStatus.DELIVERED && (deliveredAt == null || ts.isAfter(deliveredAt))) {
                rt.doorOpenedSinceDelivery = true
            }
            if (!ts.isBefore(booking.endTime)) rt.doorOpenedSinceEnd = true
        }
    }

    fun onDoorClosed(locId: UUID, boxId: UUID, ts: Instant) {
        locks.withLock(locId) {
            val rt = registry.box(locId, boxId) ?: return@withLock
            rt.setDoor(false, ts)
            val booking = bookingAt(boxId, ts)
            if (booking != null) {
                track(rt, booking)
                if (booking.status == BookingStatus.DELIVERED && rt.doorOpenedSinceDelivery) {
                    if (transition(booking, setOf(BookingStatus.DELIVERED), BookingStatus.PICKED_UP, ts)) {
                        rt.doorOpenedSinceDelivery = false
                        pinService.requestRepublish(locId)
                    }
                }
                completeIfCleared(rt, booking, ts)
            }
            status.refreshLocation(locId)
        }
    }

    fun onEnd(bookingId: UUID) {
        val snapshot = bookingRepository.findById(bookingId).orElse(null) ?: return
        locks.withLock(snapshot.locationId) {
            val booking = bookingRepository.findById(bookingId).orElse(null) ?: return@withLock
            val now = clock.instant()
            if (booking.status !in ENDABLE_BOOKING_STATUSES || now.isBefore(booking.endTime)) return@withLock
            val loc = registry.location(booking.locationId)
            val rt = registry.box(booking.locationId, booking.boxId) ?: return@withLock
            if (!loc.online || rt.reading == null) return@withLock
            track(rt, booking)
            if (rt.objectPresent || rt.doorOpen) {
                if (rt.doorOpen) rt.doorOpenedSinceEnd = true
                if (transition(booking, ENDABLE_BOOKING_STATUSES, BookingStatus.OVERDUE, now)) {
                    notify(booking.userId, NotificationType.BOOKING_OVERDUE, booking, now)
                    notify(loc.partnerUserId, NotificationType.BOOKING_OVERDUE, booking, now)
                }
                pinService.requestRepublish(booking.locationId)
            } else if (transition(booking, ENDABLE_BOOKING_STATUSES, BookingStatus.COMPLETED, now)) {
                rt.resetTracking(null)
                pinService.revokeBookingPins(booking)
            }
            status.refreshLocation(booking.locationId)
        }
    }

    fun forceComplete(locId: UUID, boxId: UUID): Boolean =
        locks.withLock(locId) {
            val now = clock.instant()
            val done = bookingAt(boxId, now)?.let { booking ->
                val moved = transition(booking, ACTIVE_BOOKING_STATUSES, BookingStatus.COMPLETED, now, endNow = true)
                if (moved) {
                    registry.box(locId, boxId)?.resetTracking(null)
                    pinService.revokeBookingPins(booking)
                }
                moved
            } ?: false
            status.refreshLocation(locId)
            done
        }

    fun syncObject(locId: UUID) {
        locks.withLock(locId) {
            if (!registry.location(locId).online) return@withLock
            val now = clock.instant()
            bookingRepository.findAllByLocationIdAndStatusIn(
                locId, setOf(BookingStatus.BOOKED, BookingStatus.IN_USE),
            ).filter { !it.startTime.isAfter(now) }.forEach { booking ->
                val rt = registry.box(locId, booking.boxId) ?: return@forEach
                if (rt.reading == null) return@forEach
                if (booking.status == BookingStatus.BOOKED && rt.objectPresent) {
                    transition(booking, setOf(BookingStatus.BOOKED), BookingStatus.IN_USE, now)
                } else if (booking.status == BookingStatus.IN_USE && !rt.objectPresent) {
                    transition(booking, setOf(BookingStatus.IN_USE), BookingStatus.BOOKED, now)
                }
            }
            status.refreshLocation(locId)
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun onConfigChanged(e: ConfigChanged) = syncObject(e.locationId)

    private fun completeIfCleared(rt: BoxRuntime, booking: Booking, ts: Instant) {
        if (ts.isBefore(booking.endTime)) return
        if (!rt.doorOpenedSinceEnd || rt.doorOpen || rt.objectPresent) return
        if (transition(booking, ACTIVE_BOOKING_STATUSES, BookingStatus.COMPLETED, ts)) {
            rt.resetTracking(null)
            pinService.revokeBookingPins(booking)
        }
    }

    private fun bookingAt(boxId: UUID, ts: Instant): Booking? =
        bookingRepository.findAllByBoxIdAndStatusIn(boxId, ACTIVE_BOOKING_STATUSES)
            .filter { !it.startTime.isAfter(ts) }
            .maxByOrNull { it.startTime }

    private fun track(rt: BoxRuntime, booking: Booking) {
        if (rt.trackedBookingId != booking.id) rt.resetTracking(booking.id)
    }

    private fun transition(
        booking: Booking,
        from: Set<BookingStatus>,
        to: BookingStatus,
        ts: Instant,
        endNow: Boolean = false,
    ): Boolean {
        val old = tx.execute {
            val b = bookingRepository.findById(booking.id!!).orElse(null)
            if (b == null || b.status !in from) null else b.status.also {
                b.status = to
                if (endNow && ts.isBefore(b.endTime)) b.endTime = ts
            }
        } ?: return false
        booking.status = to
        if (endNow && ts.isBefore(booking.endTime)) booking.endTime = ts
        events.publishEvent(
            BookingStatusChanged(booking.id!!, booking.boxId, booking.locationId, booking.userId, old, to, ts),
        )
        return true
    }

    private fun notify(recipient: UUID?, type: NotificationType, booking: Booking, ts: Instant) {
        if (recipient == null) return
        events.publishEvent(Notification(recipient, type, booking.locationId, booking.boxId, booking.id, ts))
    }

    private companion object {
        val DELIVERY_WINDOW: Duration = Duration.ofMinutes(2)
    }
}