package com.chillpod.api.stream

import com.chillpod.api.booking.BookingStatus
import com.chillpod.api.booking.BookingStatusChanged
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.BoxStatusChanged
import com.chillpod.api.common.Notification
import com.chillpod.api.mqtt.ReadingReceived
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.util.*

private val TERMINAL = setOf(BookingStatus.COMPLETED, BookingStatus.CANCELLED)

@Component
class StreamPublisher(
    private val hub: StreamHub,
    private val registry: BoxRuntimeRegistry,
) {
    @EventListener
    fun onReading(e: ReadingReceived) {
        hub.publish("reading", e.reading.toEvent(e.boxId, e.locId)) { audience(it, e.boxId, e.locId) }
    }

    @EventListener
    fun onBoxStatus(e: BoxStatusChanged) {
        hub.publish("box_status", BoxStatusEvent(e.locationId, e.boxId, e.newStatus, e.ts)) {
            audience(it, e.boxId, e.locationId)
        }
    }

    @EventListener
    fun onBookingStatus(e: BookingStatusChanged) {
        hub.sendToUser(
            e.userId,
            "booking_status",
            BookingStatusEvent(e.bookingId, e.boxId, e.locationId, e.newStatus, e.ts),
        )
        if (e.newStatus in TERMINAL) hub.closeBooking(e.bookingId)
    }

    @EventListener
    fun onNotification(e: Notification) {
        hub.sendToUser(
            e.recipientUserId,
            "notification",
            NotificationEvent(e.type, e.locationId, e.boxId, e.bookingId, e.ts),
        )
    }

    private fun audience(sub: Subscriber, boxId: UUID, locationId: UUID): Boolean = when (sub.kind) {
        StreamKind.BOX -> sub.boxId == boxId
        StreamKind.PARTNER -> registry.location(locationId).partnerUserId == sub.userId
        StreamKind.ME -> false
    }
}