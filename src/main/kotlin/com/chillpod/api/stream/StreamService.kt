package com.chillpod.api.stream

import com.chillpod.api.booking.ACTIVE_BOOKING_STATUSES
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.box.BoxRepository
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.LocationRepository
import com.chillpod.api.common.ForbiddenException
import com.chillpod.api.security.CurrentUser
import org.springframework.stereotype.Service
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.time.Clock
import java.util.*

@Service
class StreamService(
    private val hub: StreamHub,
    private val bookings: BookingRepository,
    private val locations: LocationRepository,
    private val boxes: BoxRepository,
    private val registry: BoxRuntimeRegistry,
    private val clock: Clock,
) {
    fun openBox(user: CurrentUser, boxId: UUID): SseEmitter {
        val now = clock.instant()
        val booking = bookings.findAllByBoxIdAndStatusIn(boxId, ACTIVE_BOOKING_STATUSES)
            .filter { it.userId == user.id && !it.startTime.isAfter(now) }
            .maxByOrNull { it.startTime } ?: throw ForbiddenException()
        val sub = hub.subscribe(StreamKind.BOX, user.id, boxId, booking.id)
        snapshot(sub, booking.locationId, boxId)
        return sub.emitter
    }

    fun openMe(user: CurrentUser): SseEmitter = hub.subscribe(StreamKind.ME, user.id).emitter

    fun openPartner(user: CurrentUser): SseEmitter {
        val sub = hub.subscribe(StreamKind.PARTNER, user.id)
        val owned = locations.findAllByPartnerUserId(user.id).map { it.id!! }
        if (owned.isNotEmpty()) {
            boxes.findAllByLocationIdIn(owned).forEach { snapshot(sub, it.locationId, it.id!!) }
        }
        return sub.emitter
    }

    private fun snapshot(sub: Subscriber, locationId: UUID, boxId: UUID) {
        val view = registry.view(locationId, boxId) ?: return
        hub.send(sub, "box_status", BoxStatusEvent(locationId, boxId, view.status, clock.instant()))
        view.reading?.let { hub.send(sub, "reading", it.toEvent(boxId, locationId)) }
    }
}