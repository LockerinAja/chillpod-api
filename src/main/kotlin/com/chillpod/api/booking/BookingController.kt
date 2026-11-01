package com.chillpod.api.booking

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.*

@Tag(name = "Booking")
@RestController
@RequestMapping("/api/bookings")
class BookingController(private val service: BookingService) {

    @Operation(operationId = "createBooking", summary = "Create a booking and receive the customer PIN once")
    @ApiResponses(
        ApiResponse(responseCode = "201", description = "Created"),
        ApiResponse(responseCode = "404", description = "not_found"),
        ApiResponse(responseCode = "409", description = "booking_conflict"),
        ApiResponse(responseCode = "422", description = "invalid_duration or invalid_start"),
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(user: CurrentUser, @RequestBody request: CreateBookingRequest): CreateBookingResponse =
        service.create(user.id, request)

    @Operation(operationId = "listBookings", summary = "List own bookings by scope active, upcoming or past")
    @GetMapping
    fun list(user: CurrentUser, @RequestParam(defaultValue = "active") scope: String): List<BookingDto> =
        service.list(user.id, BookingScope.parse(scope))

    @Operation(operationId = "getBooking", summary = "Get an own booking")
    @ApiResponses(ApiResponse(responseCode = "404", description = "not_found"))
    @GetMapping("/{id}")
    fun get(user: CurrentUser, @PathVariable id: UUID): BookingDto = service.get(user.id, id)

    @Operation(operationId = "cancelBooking", summary = "Cancel a booking before it starts")
    @ApiResponses(
        ApiResponse(responseCode = "404", description = "not_found"),
        ApiResponse(responseCode = "409", description = "booking_not_cancellable"),
    )
    @PostMapping("/{id}/cancel")
    fun cancel(user: CurrentUser, @PathVariable id: UUID): BookingDto = service.cancel(user.id, id)
}