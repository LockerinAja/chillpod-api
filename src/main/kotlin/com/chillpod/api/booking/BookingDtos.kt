package com.chillpod.api.booking

import com.chillpod.api.common.ApiException
import com.chillpod.api.common.ErrorCode
import java.time.Instant
import java.util.*

data class CreateBookingRequest(
    val locationId: UUID,
    val mode: BookingMode,
    val start: Instant? = null,
    val durationMin: Int,
)

data class BookingDto(
    val id: UUID,
    val locationId: UUID,
    val locationName: String,
    val boxId: UUID,
    val boxLabel: String,
    val mode: BookingMode,
    val status: BookingStatus,
    val startTime: Instant,
    val endTime: Instant,
    val durationMin: Long,
    val deliveryPinIssued: Boolean,
    val deliveryPinUsed: Boolean,
    val coolerSuppressed: Boolean,
)

data class CreateBookingResponse(val booking: BookingDto, val pin: String)

data class AvailabilityResponse(val available: Boolean, val freeBoxes: Int)

enum class BookingScope {
    ACTIVE, UPCOMING, PAST;

    companion object {
        fun parse(value: String): BookingScope =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: throw ApiException(ErrorCode.VALIDATION_ERROR, "scope must be active, upcoming or past")
    }
}