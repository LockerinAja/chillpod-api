package com.chillpod.api.partner

import com.chillpod.api.booking.BookingDto
import com.chillpod.api.booking.BookingStatus
import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.time.LocalDate
import java.util.*

@Tag(name = "Partner")
@RestController
@RequestMapping("/api/partner")
@ApiResponses(
    ApiResponse(responseCode = "400", description = "validation_error"),
    ApiResponse(responseCode = "403", description = "forbidden"),
)
class PartnerController(
    private val query: PartnerQueryService,
    private val stats: PartnerStatsService,
) {
    @Operation(
        operationId = "getPartnerOverview",
        summary = "Owned locations with box status, latest reading and latency"
    )
    @GetMapping("/overview")
    fun overview(user: CurrentUser): OverviewDto = query.overview(user)

    @Operation(operationId = "getPartnerBoxBooking", summary = "Current booking of an owned box")
    @ApiResponses(ApiResponse(responseCode = "204", description = "no current booking"))
    @GetMapping("/boxes/{boxId}/booking")
    fun boxBooking(user: CurrentUser, @PathVariable boxId: UUID): ResponseEntity<BookingDto> =
        query.boxBooking(user, boxId)?.let { ResponseEntity.ok(it) } ?: ResponseEntity.noContent().build()

    @Operation(operationId = "listPartnerBookings", summary = "Bookings of owned locations, paged and sortable")
    @GetMapping("/bookings")
    fun bookings(
        user: CurrentUser,
        @RequestParam(required = false) locationId: UUID?,
        @RequestParam(required = false) status: BookingStatus?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) from: Instant?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) to: Instant?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): PageDto<BookingDto> = query.bookingsPage(user, locationId, status, from, to, sort, page, size)

    @Operation(
        operationId = "getWeeklyComparison",
        summary = "Booking count and average duration, this week against last week"
    )
    @GetMapping("/stats/weekly-comparison")
    fun weekly(
        user: CurrentUser,
        @RequestParam(required = false) locationId: UUID?,
        @RequestParam(required = false) tz: String?,
    ): WeeklyComparisonDto = stats.weekly(user, locationId, tz)

    @Operation(operationId = "getBookingsPerDay", summary = "Bookings per local day, zero-filled")
    @GetMapping("/stats/bookings-per-day")
    fun perDay(
        user: CurrentUser,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate?,
        @RequestParam(required = false) locationId: UUID?,
        @RequestParam(required = false) tz: String?,
    ): List<DayCountDto> = stats.perDay(user, from, to, locationId, tz)

    @Operation(operationId = "getPartnerLatency", summary = "Current and last hour device latency per owned location")
    @GetMapping("/latency")
    fun latency(user: CurrentUser, @RequestParam(required = false) locationId: UUID?): List<LocationLatencyDto> =
        query.latency(user, locationId)
}