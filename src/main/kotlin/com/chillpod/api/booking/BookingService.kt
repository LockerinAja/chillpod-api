package com.chillpod.api.booking

import com.chillpod.api.box.Box
import com.chillpod.api.box.BoxRepository
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.LocationRepository
import com.chillpod.api.common.*
import com.chillpod.api.pin.PinService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.*

private val TERMINAL = setOf(BookingStatus.COMPLETED, BookingStatus.CANCELLED)
private const val PAST_LIMIT = 100

@Service
class BookingService(
    private val bookings: BookingRepository,
    private val boxes: BoxRepository,
    private val locations: LocationRepository,
    private val registry: BoxRuntimeRegistry,
    private val pins: PinService,
    private val locks: LocationLocks,
    private val tx: TransactionTemplate,
    private val events: ApplicationEventPublisher,
    private val clock: Clock,
) {
    fun availability(locationId: UUID, mode: BookingMode, start: Instant?, durationMin: Int): AvailabilityResponse {
        requireLocation(locationId)
        val window = BookingRules.window(start, durationMin, clock.instant())
        val free = freeBoxes(locationId, mode, window).size
        return AvailabilityResponse(free > 0, free)
    }

    fun create(userId: UUID, req: CreateBookingRequest): CreateBookingResponse {
        requireLocation(req.locationId)
        val window = BookingRules.window(req.start, req.durationMin, clock.instant())
        try {
            return locks.withLock(req.locationId) {
                tx.execute { createLocked(userId, req, window) }
            }
        } catch (e: DataIntegrityViolationException) {
            if (e.isExclusionViolation()) throw BookingConflictException()
            throw e
        }
    }

    fun cancel(userId: UUID, id: UUID): BookingDto {
        val locationId = (bookings.findByIdAndUserId(id, userId) ?: throw NotFoundException()).locationId
        return locks.withLock(locationId) {
            tx.execute { cancelLocked(userId, id) }
        }
    }

    fun get(userId: UUID, id: UUID): BookingDto =
        toDto(bookings.findByIdAndUserId(id, userId) ?: throw NotFoundException())

    fun list(userId: UUID, scope: BookingScope): List<BookingDto> {
        val now = clock.instant()
        val all = bookings.findAllByUserIdOrderByStartTimeDesc(userId)
        val picked = when (scope) {
            BookingScope.ACTIVE -> all
                .filter { it.status !in TERMINAL && !it.startTime.isAfter(now) }
                .sortedBy { it.endTime }

            BookingScope.UPCOMING -> all
                .filter { it.status !in TERMINAL && it.startTime.isAfter(now) }
                .sortedBy { it.startTime }

            BookingScope.PAST -> all.filter { it.status in TERMINAL }.take(PAST_LIMIT)
        }
        return toDtos(picked)
    }

    private fun createLocked(
        userId: UUID,
        req: CreateBookingRequest,
        window: BookingRules.Window
    ): CreateBookingResponse {
        bookings.lockLocation(req.locationId.advisoryKey())
        val box = freeBoxes(req.locationId, req.mode, window).firstOrNull() ?: throw BookingConflictException()
        val saved = bookings.saveAndFlush(
            Booking(box.id!!, req.locationId, userId, req.mode, window.start, window.end)
        )
        val pin = pins.createCustomerPin(saved)
        return CreateBookingResponse(toDto(saved), pin)
    }

    private fun cancelLocked(userId: UUID, id: UUID): BookingDto {
        val booking = bookings.findByIdAndUserId(id, userId) ?: throw NotFoundException()
        val now = clock.instant()
        if (booking.status != BookingStatus.BOOKED || booking.deliveryPinUsed || !now.isBefore(booking.endTime)) {
            throw BookingNotCancellableException()
        }
        booking.status = BookingStatus.CANCELLED
        bookings.saveAndFlush(booking)
        pins.revokeBookingPins(booking)
        events.publishEvent(
            BookingStatusChanged(
                id, booking.boxId, booking.locationId, userId,
                BookingStatus.BOOKED, BookingStatus.CANCELLED, now,
            )
        )
        return toDto(booking)
    }

    private fun freeBoxes(locationId: UUID, mode: BookingMode, window: BookingRules.Window): List<Box> {
        if (!registry.location(locationId).online) return emptyList()
        return boxes.findFreeBoxes(locationId, mode == BookingMode.COOLING, window.start, window.end)
    }

    private fun requireLocation(locationId: UUID) {
        if (!locations.existsById(locationId)) throw NotFoundException()
    }

    private fun toDto(booking: Booking): BookingDto = toDtos(listOf(booking)).first()

    fun toDtos(list: List<Booking>): List<BookingDto> {
        if (list.isEmpty()) return emptyList()
        val boxMap = boxes.findAllById(list.map { it.boxId }.toSet()).associateBy { it.id!! }
        val locationMap = locations.findAllById(list.map { it.locationId }.toSet()).associateBy { it.id!! }
        return list.map { b ->
            BookingDto(
                id = b.id!!,
                locationId = b.locationId,
                locationName = locationMap[b.locationId]?.name.orEmpty(),
                boxId = b.boxId,
                boxLabel = boxMap[b.boxId]?.label.orEmpty(),
                mode = b.mode,
                status = b.status,
                startTime = b.startTime,
                endTime = b.endTime,
                durationMin = Duration.between(b.startTime, b.endTime).toMinutes(),
                deliveryPinIssued = b.deliveryPinIssued,
                deliveryPinUsed = b.deliveryPinUsed,
                coolerSuppressed = b.coolerSuppressed,
            )
        }
    }
}