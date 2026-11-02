package com.chillpod.api.stream

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.*

fun sse(emitter: SseEmitter): ResponseEntity<SseEmitter> =
    ResponseEntity.ok()
        .header(HttpHeaders.CACHE_CONTROL, "no-cache")
        .header("X-Accel-Buffering", "no")
        .body(emitter)

@Tag(name = "Stream")
@RestController
@RequestMapping("/api/stream")
class StreamController(private val service: StreamService) {

    @Operation(operationId = "streamBox", summary = "Live readings and status of a box with an active booking")
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            content = [Content(
                mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                schema = Schema(oneOf = [ReadingEvent::class, BoxStatusEvent::class]),
            )],
        ),
        ApiResponse(responseCode = "403", description = "forbidden"),
    )
    @GetMapping("/boxes/{boxId}", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun box(user: CurrentUser, @PathVariable boxId: UUID) = sse(service.openBox(user, boxId))

    @Operation(operationId = "streamMe", summary = "Own booking status changes and notifications")
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            content = [Content(
                mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                schema = Schema(oneOf = [BookingStatusEvent::class, NotificationEvent::class, CommandResultEvent::class]),
            )],
        ),
    )
    @GetMapping("/me", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun me(user: CurrentUser) = sse(service.openMe(user))
}