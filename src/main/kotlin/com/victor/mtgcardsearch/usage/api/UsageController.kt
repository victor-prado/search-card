package com.victor.mtgcardsearch.usage.api

import com.victor.mtgcardsearch.feedback.api.ClientIpResolver
import com.victor.mtgcardsearch.usage.service.UsageRecorder
import com.victor.mtgcardsearch.usage.service.UsageReport
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue

@RestController
class UsageController(
    private val recorder: UsageRecorder,
    private val clientIp: ClientIpResolver,
    private val json: JsonMapper,
) {
    /**
     * The browser's daily visit and behaviour events, as JSON. Also taken as `text/plain`: that is what
     * `navigator.sendBeacon` sends cross-origin without a CORS preflight. 204; 400 for a malformed body or
     * too many events; 429 after too many from the same IP.
     */
    @PostMapping("/api/usage", consumes = [MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_PLAIN_VALUE])
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun report(@RequestBody body: String, request: HttpServletRequest) {
        val report = try {
            json.readValue<UsageReport>(body)
        } catch (e: JacksonException) {
            throw IllegalArgumentException("The body must be a JSON object with visit and/or events")
        }
        recorder.reported(report, clientIp.resolve(request))
    }
}
