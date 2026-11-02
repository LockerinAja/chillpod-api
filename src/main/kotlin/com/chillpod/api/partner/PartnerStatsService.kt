package com.chillpod.api.partner

import com.chillpod.api.common.ApiException
import com.chillpod.api.common.ErrorCode
import com.chillpod.api.security.CurrentUser
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import java.sql.Timestamp
import java.time.*
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.*
import kotlin.math.round

@Service
class PartnerStatsService(
    private val scope: PartnerScope,
    private val jdbc: JdbcClient,
    private val clock: Clock,
) {
    fun weekly(user: CurrentUser, locationId: UUID?, tz: String?): WeeklyComparisonDto {
        val ids = scope.locationIds(user, locationId)
        val zone = zone(tz)
        val thisStart = LocalDate.now(clock.withZone(zone))
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zone)
        return WeeklyComparisonDto(
            thisWeek = week(ids, thisStart.toInstant(), thisStart.plusWeeks(1).toInstant()),
            lastWeek = week(ids, thisStart.minusWeeks(1).toInstant(), thisStart.toInstant()),
        )
    }

    fun perDay(user: CurrentUser, from: LocalDate?, to: LocalDate?, locationId: UUID?, tz: String?): List<DayCountDto> {
        val ids = scope.locationIds(user, locationId)
        val zone = zone(tz)
        val end = to ?: LocalDate.now(clock.withZone(zone))
        val start = from ?: end.minusDays(13)
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) + 1 > MAX_DAYS) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "from must not be after to and the range is at most 92 days")
        }
        val counts: Map<LocalDate, Long> = if (ids.isEmpty()) emptyMap() else jdbc.sql(
            """
            SELECT CAST(start_time AT TIME ZONE :tz AS date) AS day, count(*) AS bookings
            FROM bookings
            WHERE location_id IN (:ids) AND status <> 'cancelled'
              AND start_time >= :from AND start_time < :to
            GROUP BY day
            """
        )
            .param("tz", zone.id)
            .param("ids", ids)
            .param("from", Timestamp.from(start.atStartOfDay(zone).toInstant()))
            .param("to", Timestamp.from(end.plusDays(1).atStartOfDay(zone).toInstant()))
            .query { rs, _ -> rs.getObject("day", LocalDate::class.java) to rs.getLong("bookings") }
            .list()
            .toMap()
        return generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(end) }
            .map { DayCountDto(it, counts[it] ?: 0) }
            .toList()
    }

    private fun week(ids: List<UUID>, from: Instant, to: Instant): WeekStatsDto {
        if (ids.isEmpty()) return WeekStatsDto(from, to, 0, 0.0)
        return jdbc.sql(
            """
            SELECT count(*) AS bookings,
                   coalesce(avg(extract(epoch FROM (end_time - start_time)) / 60), 0) AS avg_min
            FROM bookings
            WHERE location_id IN (:ids) AND status <> 'cancelled'
              AND start_time >= :from AND start_time < :to
            """
        )
            .param("ids", ids)
            .param("from", Timestamp.from(from))
            .param("to", Timestamp.from(to))
            .query { rs, _ -> WeekStatsDto(from, to, rs.getLong("bookings"), round(rs.getDouble("avg_min") * 10) / 10) }
            .single()
    }

    private fun zone(tz: String?): ZoneId =
        try {
            ZoneId.of(tz ?: "UTC")
        } catch (e: DateTimeException) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "Unknown time zone")
        }

    private companion object {
        const val MAX_DAYS = 92
    }
}