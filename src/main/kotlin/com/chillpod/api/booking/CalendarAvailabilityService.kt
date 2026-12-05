package com.chillpod.api.booking

import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.LocationRepository
import com.chillpod.api.common.ApiException
import com.chillpod.api.common.ErrorCode
import com.chillpod.api.common.NotFoundException
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class CalendarAvailabilitySlot(val start: Instant, val freeBoxes: Int)
data class CalendarAvailabilityResponse(val online: Boolean, val slots: List<CalendarAvailabilitySlot>)

@Service
class CalendarAvailabilityService(
    private val locations: LocationRepository,
    private val registry: BoxRuntimeRegistry,
    private val jdbc: NamedParameterJdbcTemplate,
    private val clock: Clock,
) {
    fun get(locationId: UUID, mode: BookingMode, from: Instant, to: Instant, durationMin: Int): CalendarAvailabilityResponse {
        if (!locations.existsById(locationId)) throw NotFoundException()
        val span = Duration.between(from, to)
        if (span.isZero || span.isNegative || span > Duration.ofDays(8)) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "Calendar range must be greater than zero and at most 8 days")
        }
        val lastStart = from.plusSeconds((span.minusNanos(1).seconds / SLOT_SECONDS) * SLOT_SECONDS)
        val now = clock.instant()
        BookingRules.window(from, durationMin, now)
        BookingRules.window(lastStart, durationMin, now)
        if (!registry.location(locationId).online) return CalendarAvailabilityResponse(false, emptyList())

        val args = MapSqlParameterSource()
            .addValue("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
            .addValue("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
            .addValue("locationId", locationId)
            .addValue("cooling", mode == BookingMode.COOLING)
            .addValue("durationMin", durationMin)
        val slots = jdbc.query(SQL, args) { rs, _ ->
            CalendarAvailabilitySlot(rs.getObject("slot", OffsetDateTime::class.java).toInstant(), rs.getInt("free_boxes"))
        }
        return CalendarAvailabilityResponse(true, slots)
    }

    private companion object {
        const val SLOT_SECONDS = 30 * 60L
        const val SQL = """
            SELECT s.slot, COUNT(b.id)::integer AS free_boxes
            FROM generate_series(CAST(:from AS timestamptz), CAST(:to AS timestamptz) - interval '1 microsecond', interval '30 minutes') AS s(slot)
            LEFT JOIN boxes b ON b.location_id = :locationId
              AND b.admin_state = 'available'
              AND (:cooling = FALSE OR b.has_cooler = TRUE)
              AND NOT EXISTS (
                SELECT 1 FROM bookings bk
                WHERE bk.box_id = b.id
                  AND (bk.status = 'overdue'
                       OR (bk.status <> 'cancelled'
                           AND bk.time_range && tstzrange(s.slot, s.slot + (:durationMin * interval '1 minute'), '[)')))
              )
            GROUP BY s.slot
            ORDER BY s.slot
        """
    }
}
