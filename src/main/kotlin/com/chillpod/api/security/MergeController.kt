package com.chillpod.api.security

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Meta")
@RestController
@RequestMapping("/api/me")
class MergeController(private val service: MergeService) {

    @Operation(operationId = "mergeGuest", summary = "Move a guest's bookings into the existing signed-in account")
    @ApiResponses(
        ApiResponse(responseCode = "400", description = "validation_error"),
        ApiResponse(responseCode = "422", description = "invalid_guest_token"),
    )
    @PostMapping("/merge")
    fun merge(user: CurrentUser, @Valid @RequestBody body: MergeRequest): MergeResponse =
        service.merge(user, body.guestAccessToken)
}