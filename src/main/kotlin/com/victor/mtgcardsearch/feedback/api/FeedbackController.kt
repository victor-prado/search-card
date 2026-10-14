package com.victor.mtgcardsearch.feedback.api

import com.victor.mtgcardsearch.feedback.service.FeedbackForm
import com.victor.mtgcardsearch.feedback.service.FeedbackService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class FeedbackController(private val feedbackService: FeedbackService) {

    /**
     * The "Dar feedback" dialog: 201 without a body. 400 when both answers are empty or a field is
     * too long, 429 (with `Retry-After`) after too many from the same IP.
     */
    @PostMapping("/api/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    fun submit(@RequestBody form: FeedbackForm, request: HttpServletRequest) {
        // Behind Render's proxy, the real client IP comes from X-Forwarded-For (server.forward-headers-strategy)
        feedbackService.submit(form, request.remoteAddr)
    }
}
