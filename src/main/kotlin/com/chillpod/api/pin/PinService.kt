package com.chillpod.api.pin

import com.chillpod.api.booking.Booking
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.booking.BookingStatus
import com.chillpod.api.common.BookingEndedException
import com.chillpod.api.common.NotFoundException
import com.chillpod.api.common.advisoryKey
import jakarta.transaction.Transactional
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

data class IssuedPin(val pin: String, val validTo: Instant)

data class PinListChanged(val locationId: UUID)

@Service
class PinService(
    private val pinRepository: PinRepository,
    private val bookingRepository: BookingRepository,
    private val hasher: PinHasher,
    private val events: ApplicationEventPublisher,
) {
    @Transactional
    fun createCustomerPin(booking: Booking): String {
        bookingRepository.lockLocation(booking.locationId.advisoryKey())
        return issue(booking, PinType.CUSTOMER, booking.startTime, booking.endTime.plus(CUSTOMER_TAIL)).pin
    }

    @Transactional
    fun createDeliveryPin(userId: UUID, bookingId: UUID): IssuedPin {
        val booking = bookingRepository.findByIdAndUserId(bookingId, userId) ?: throw NotFoundException()
        val now = Instant.now()
        if (booking.status == BookingStatus.CANCELLED) throw BookingEndedException("Booking is cancelled")
        if (booking.status == BookingStatus.COMPLETED || !now.isBefore(booking.endTime)) throw BookingEndedException()
        bookingRepository.lockLocation(booking.locationId.advisoryKey())
        pinRepository.revokeDeliveryPins(bookingId, now)
        val validFrom = maxOf(now, booking.startTime)
        val validTo = minOf(validFrom.plus(DELIVERY_WINDOW), booking.endTime)
        val issued = issue(booking, PinType.DELIVERY, validFrom, validTo)
        bookingRepository.save(booking.apply { deliveryPinIssued = true })
        return issued
    }

    @Transactional
    fun markUsed(pinId: UUID, usedAt: Instant) {
        val pin = pinRepository.findById(pinId).orElse(null) ?: return
        if (pin.type != PinType.DELIVERY || pin.usedAt != null) return
        pin.usedAt = usedAt
        bookingRepository.findById(pin.bookingId).ifPresent { it.deliveryPinUsed = true }
        requestRepublish(pin.locationId)
    }

    @Transactional
    fun revokeBookingPins(booking: Booking) {
        pinRepository.revokeAll(booking.id!!, Instant.now())
        requestRepublish(booking.locationId)
    }

    fun requestRepublish(locationId: UUID) = events.publishEvent(PinListChanged(locationId))

    private fun issue(booking: Booking, type: PinType, validFrom: Instant, validTo: Instant): IssuedPin {
        val active = pinRepository.findActiveByLocationId(booking.locationId, Instant.now())
        val pin = uniquePin(active)
        val salt = hasher.newSalt()
        pinRepository.save(
            Pin(
                bookingId = booking.id!!,
                boxId = booking.boxId,
                locationId = booking.locationId,
                type = type,
                salt = salt,
                hash = hasher.hash(salt, pin),
                validFrom = validFrom.truncatedTo(ChronoUnit.SECONDS),
                validTo = validTo.truncatedTo(ChronoUnit.SECONDS),
            )
        )
        requestRepublish(booking.locationId)
        return IssuedPin(pin, validTo)
    }

    private fun uniquePin(active: List<Pin>): String {
        repeat(MAX_ATTEMPTS) {
            val candidate = hasher.newPin()
            if (active.none { hasher.hash(it.salt, candidate) == it.hash }) return candidate
        }
        throw IllegalStateException("No free PIN found")
    }

    private companion object {
        const val MAX_ATTEMPTS = 50
        val CUSTOMER_TAIL: Duration = Duration.ofDays(30)
        val DELIVERY_WINDOW: Duration = Duration.ofHours(24)
    }
}