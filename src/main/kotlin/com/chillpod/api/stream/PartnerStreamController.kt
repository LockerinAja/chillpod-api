package com.chillpod.api.stream

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Partner")
@RestController
@RequestMapping("/api/partner/stream")
class PartnerStreamController(private val service: StreamService) {

    @Operation(
        operationId = "streamPartner",
        summary = "Live readings, box status and notifications for owned locations"
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            content = [Content(
                mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                schema = Schema(
                    oneOf = [ReadingEvent::class, BoxStatusEvent::class, BookingStatusEvent::class,
                        NotificationEvent::class, CommandResultEvent::class],
                ),
            )],
        ),
    )
    @GetMapping(produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun stream(user: CurrentUser) = sse(service.openPartner(user))
}