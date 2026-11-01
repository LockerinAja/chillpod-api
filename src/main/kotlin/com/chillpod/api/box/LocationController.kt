package com.chillpod.api.box

import com.chillpod.api.booking.AvailabilityResponse
import com.chillpod.api.booking.BookingMode
import com.chillpod.api.booking.BookingService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.*

@Tag(name = "Location")
@RestController
@RequestMapping("/api/locations")
class LocationController(
    private val service: LocationService,
    private val bookingService: BookingService,
) {
    @Operation(operationId = "listLocations", summary = "Locations with address and free box count")
    @GetMapping
    fun list(): List<LocationDto> = service.list()

    @Operation(operationId = "getAvailability", summary = "Free boxes for a mode, start and duration")
    @ApiResponses(
        ApiResponse(responseCode = "404", description = "not_found"),
        ApiResponse(responseCode = "422", description = "invalid_duration or invalid_start"),
    )
    @GetMapping("/{id}/availability")
    fun availability(
        @PathVariable id: UUID,
        @RequestParam mode: BookingMode,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) start: Instant?,
        @RequestParam durationMin: Int,
    ): AvailabilityResponse = bookingService.availability(id, mode, start, durationMin)
}