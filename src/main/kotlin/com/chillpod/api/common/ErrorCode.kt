package com.chillpod.api.common

import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

enum class ErrorCode(val value: String, val status: HttpStatus) {
    UNAUTHORIZED("unauthorized", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("forbidden", HttpStatus.FORBIDDEN),
    NOT_FOUND("not_found", HttpStatus.NOT_FOUND),
    VALIDATION_ERROR("validation_error", HttpStatus.BAD_REQUEST),
    INVALID_DURATION("invalid_duration", HttpStatus.valueOf(422)),
    BOOKING_CONFLICT("booking_conflict", HttpStatus.CONFLICT),
    BOOKING_NOT_CANCELLABLE("booking_not_cancellable", HttpStatus.CONFLICT),
    BOOKING_ENDED("booking_ended", HttpStatus.CONFLICT),
    DEVICE_OFFLINE("device_offline", HttpStatus.CONFLICT),
    INTERNAL_ERROR("internal_error", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_START("invalid_start", HttpStatus.valueOf(422)),
    INVALID_GUEST_TOKEN("invalid_guest_token", HttpStatus.valueOf(422))
}

fun problemOf(code: ErrorCode, detail: String?): ProblemDetail =
    ProblemDetail.forStatusAndDetail(code.status, detail).apply {
        title = code.status.reasonPhrase
        setProperty("code", code.value)
    }