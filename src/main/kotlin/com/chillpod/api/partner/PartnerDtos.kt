package com.chillpod.api.partner

import com.chillpod.api.box.BoxStatus
import com.chillpod.api.stream.ReadingEvent
import java.time.Instant
import java.time.LocalDate
import java.util.*

data class BoxOverviewDto(
    val id: UUID,
    val label: String,
    val hasCooler: Boolean,
    val status: BoxStatus,
    val currentBookingId: UUID?,
    val reading: ReadingEvent?,
)

data class LocationOverviewDto(
    val id: UUID,
    val name: String,
    val address: String,
    val latencyMs: Int?,
    val latencyTs: Instant?,
    val boxes: List<BoxOverviewDto>,
)

data class OverviewDto(val locations: List<LocationOverviewDto>)

data class PageDto<T>(val items: List<T>, val page: Int, val size: Int, val total: Long)

data class WeekStatsDto(val from: Instant, val to: Instant, val bookings: Long, val avgDurationMin: Double)

data class WeeklyComparisonDto(val thisWeek: WeekStatsDto, val lastWeek: WeekStatsDto)

data class DayCountDto(val date: LocalDate, val bookings: Long)

data class LatencyPointDto(val ts: Instant, val rttMs: Int)

data class LocationLatencyDto(
    val locationId: UUID,
    val currentMs: Int?,
    val currentTs: Instant?,
    val series: List<LatencyPointDto>,
)