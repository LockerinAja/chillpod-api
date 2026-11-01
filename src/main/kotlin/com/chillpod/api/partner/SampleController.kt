package com.chillpod.api.partner

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.*

@Tag(name = "Partner")
@RestController
@RequestMapping("/api/partner/boxes")
class SampleController(private val service: SampleService) {

    @Operation(operationId = "getBoxSamples", summary = "Reduced sensor samples of an owned box, default last 24 hours")
    @ApiResponses(
        ApiResponse(responseCode = "400", description = "validation_error"),
        ApiResponse(responseCode = "403", description = "forbidden"),
    )
    @GetMapping("/{boxId}/samples")
    fun samples(
        user: CurrentUser,
        @PathVariable boxId: UUID,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) from: Instant?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) to: Instant?,
    ): List<SampleDto> = service.list(user, boxId, from, to)
}