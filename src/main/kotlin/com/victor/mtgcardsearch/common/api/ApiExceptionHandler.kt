package com.victor.mtgcardsearch.common.api

import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.ErrorResponseException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import java.time.Duration

/**
 * Every API error is an RFC 9457 problem (`application/problem+json`: type, title, status, detail, instance).
 * The base class covers Spring MVC's own errors (missing or malformed parameter → 400, unknown route → 404…)
 * and any [ErrorResponseException], such as [NotFoundException].
 */
@RestControllerAdvice
class ApiExceptionHandler : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Invalid filter or paging values; the services' messages are written for API users. */
    @ExceptionHandler(IllegalArgumentException::class)
    fun badRequest(e: IllegalArgumentException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message ?: "Invalid request")

    /** Anything unexpected: log it, but never send internals to the client. */
    @ExceptionHandler(Exception::class)
    fun unexpected(e: Exception): ProblemDetail {
        log.error("Unexpected error", e)
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error")
    }
}

/** 404 with a problem body, e.g. an unknown card id. */
class NotFoundException(detail: String) :
    ErrorResponseException(HttpStatus.NOT_FOUND, ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, detail), null)

/** 429 with a problem body and `Retry-After` (whole seconds, at least 1), e.g. too many feedbacks from one IP. */
class TooManyRequestsException(retryAfter: Duration) :
    ErrorResponseException(
        HttpStatus.TOO_MANY_REQUESTS,
        ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again later"),
        null,
    ) {
    init {
        val seconds = maxOf(1, retryAfter.toSeconds() + if (retryAfter.toNanosPart() > 0) 1 else 0)
        headers.set(HttpHeaders.RETRY_AFTER, seconds.toString())
    }
}
