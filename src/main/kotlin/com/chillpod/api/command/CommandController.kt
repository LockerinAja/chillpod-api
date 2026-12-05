package com.chillpod.api.command

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.*

@Tag(name = "Command")
@RestController
class CommandController(private val service: CommandService) {

    @Operation(operationId = "unlockBooking", summary = "Remote unlock for a started booking")
    @ApiResponses(
        ApiResponse(responseCode = "202", description = "accepted"),
        ApiResponse(responseCode = "403", description = "forbidden"),
        ApiResponse(responseCode = "404", description = "not_found"),
        ApiResponse(responseCode = "409", description = "device_offline or booking_ended"),
    )
    @PostMapping("/api/bookings/{id}/unlock")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun unlock(user: CurrentUser, @PathVariable id: UUID) =
        CommandAcceptedResponse(service.unlockBooking(user.id, id))

    @Operation(operationId = "coolerOffBooking", summary = "Switch off the cooler of a running Cooling booking")
    @ApiResponses(
        ApiResponse(responseCode = "202", description = "accepted"),
        ApiResponse(responseCode = "400", description = "validation_error"),
        ApiResponse(responseCode = "404", description = "not_found"),
        ApiResponse(responseCode = "409", description = "device_offline or booking_ended"),
    )
    @PostMapping("/api/bookings/{id}/cooler-off")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun coolerOff(user: CurrentUser, @PathVariable id: UUID) =
        CommandAcceptedResponse(service.coolerOffBooking(user.id, id))

    @Operation(operationId = "coolerOnBooking", summary = "Switch the cooler back on during a running Cooling booking")
    @ApiResponses(
        ApiResponse(responseCode = "202", description = "accepted"),
        ApiResponse(responseCode = "400", description = "validation_error"),
        ApiResponse(responseCode = "404", description = "not_found"),
        ApiResponse(responseCode = "409", description = "device_offline or booking_ended"),
    )
    @PostMapping("/api/bookings/{id}/cooler-on")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun coolerOn(user: CurrentUser, @PathVariable id: UUID) =
        CommandAcceptedResponse(service.coolerOnBooking(user.id, id))

    @Operation(operationId = "getCommand", summary = "Result of a command issued by the caller")
    @ApiResponses(ApiResponse(responseCode = "404", description = "not_found"))
    @GetMapping("/api/commands/{commandId}")
    fun get(user: CurrentUser, @PathVariable commandId: UUID): CommandDto = service.get(user.id, commandId)
}