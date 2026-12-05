package com.chillpod.api.command

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.*

@Tag(name = "Partner")
@RestController
@RequestMapping("/api/partner")
@ApiResponses(
    ApiResponse(responseCode = "202", description = "accepted"),
    ApiResponse(responseCode = "403", description = "forbidden"),
    ApiResponse(responseCode = "409", description = "device_offline"),
)
class PartnerCommandController(private val service: CommandService) {

    @Operation(operationId = "partnerUnlock", summary = "Force unlock a box")
    @PostMapping("/boxes/{boxId}/unlock")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun unlock(user: CurrentUser, @PathVariable boxId: UUID) = accept(user, boxId, CommandType.UNLOCK)

    @Operation(operationId = "partnerDeactivate", summary = "Deactivate a box")
    @PostMapping("/boxes/{boxId}/deactivate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun deactivate(user: CurrentUser, @PathVariable boxId: UUID) = accept(user, boxId, CommandType.DEACTIVATE)

    @Operation(operationId = "partnerActivate", summary = "Activate a box")
    @PostMapping("/boxes/{boxId}/activate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun activate(user: CurrentUser, @PathVariable boxId: UUID) = accept(user, boxId, CommandType.ACTIVATE)

    @Operation(operationId = "partnerMaintenance", summary = "Set or clear maintenance on a box")
    @PostMapping("/boxes/{boxId}/maintenance")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun maintenance(user: CurrentUser, @PathVariable boxId: UUID, @RequestBody body: MaintenanceRequest) =
        accept(user, boxId, if (body.enabled) CommandType.MAINTENANCE_ON else CommandType.MAINTENANCE_OFF)

    @Operation(operationId = "partnerCoolerOff", summary = "Switch off the cooler of a box")
    @PostMapping("/boxes/{boxId}/cooler-off")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun coolerOff(user: CurrentUser, @PathVariable boxId: UUID) =
        CommandAcceptedResponse(service.partnerCoolerOff(user, boxId))

    @Operation(operationId = "partnerCoolerOn", summary = "Switch the cooler of a box back on")
    @PostMapping("/boxes/{boxId}/cooler-on")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun coolerOn(user: CurrentUser, @PathVariable boxId: UUID) =
        CommandAcceptedResponse(service.partnerCoolerOn(user, boxId))

    @Operation(operationId = "partnerReset", summary = "Force the box back to Available and complete its booking")
    @PostMapping("/boxes/{boxId}/reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun reset(user: CurrentUser, @PathVariable boxId: UUID) = CommandAcceptedResponse(service.reset(user, boxId))

    @Operation(operationId = "partnerDeactivateAll", summary = "Deactivate every box of a location")
    @PostMapping("/locations/{locationId}/deactivate-all")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun deactivateAll(user: CurrentUser, @PathVariable locationId: UUID) =
        BulkCommandAcceptedResponse(service.deactivateAll(user, locationId))

    private fun accept(user: CurrentUser, boxId: UUID, type: CommandType) =
        CommandAcceptedResponse(service.partnerCommand(user, boxId, type))
}