package com.chillpod.api.common

import org.slf4j.LoggerFactory
import org.springframework.http.*
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {

    private val log = LoggerFactory.getLogger(javaClass)
    
    @ExceptionHandler(ApiException::class)
    fun handleApi(ex: ApiException): ResponseEntity<ProblemDetail> =
        ResponseEntity.status(ex.errorCode.status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problemOf(ex.errorCode, ex.message))

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException): ResponseEntity<ProblemDetail> =
        ResponseEntity.status(HttpStatus.FORBIDDEN).body(problemOf(ErrorCode.FORBIDDEN, "Access denied"))

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception): ResponseEntity<ProblemDetail> {
        log.error("Unhandled exception", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(problemOf(ErrorCode.INTERNAL_ERROR, "Unexpected error"))
    }

    override fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest
    ): ResponseEntity<Any>? {
        val problem = ex.body
        problem.detail = "Request validation failed"
        problem.setProperty(
            "errors",
            ex.bindingResult.fieldErrors.map { mapOf("field" to it.field, "message" to it.defaultMessage) }
        )
        return handleExceptionInternal(ex, problem, headers, status, request)
    }

    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest
    ): ResponseEntity<Any>? {
        if (body is ProblemDetail && body.properties?.containsKey("code") != true) {
            val code = when {
                statusCode.value() == 404 -> ErrorCode.NOT_FOUND
                statusCode.is4xxClientError -> ErrorCode.VALIDATION_ERROR
                else -> ErrorCode.INTERNAL_ERROR
            }
            body.setProperty("code", code.value)
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request)
    }
}