package com.victor.mtgcardsearch.feedback.api

import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * The client IP for the feedback rate limit. On Render, every request to a public web service passes
 * through Cloudflare and then Render's load balancer, so the connection address — and the rightmost
 * public entry of X-Forwarded-For — is a Cloudflare server that changes from one request to the next.
 * Cloudflare writes the real client IP in `CF-Connecting-IP` and overwrites any value the client
 * sends, so that header is the one to trust (Render's docs say the same). Without it (local
 * development, tests) the connection address is used.
 */
@Component
class ClientIpResolver(
    /** `feedback.client-ip-header` (env FEEDBACK_CLIENT_IP_HEADER); empty uses only the connection address. */
    @Value("\${feedback.client-ip-header:}") private val header: String,
) {
    fun resolve(request: HttpServletRequest): String {
        if (header.isBlank()) return request.remoteAddr
        val value = request.getHeader(header)?.trim()
        return if (value != null && IP.matches(value)) value else request.remoteAddr
    }

    private companion object {
        /** IPv4 or IPv6, nothing else: a malformed header falls back to the connection address. */
        val IP = Regex("[0-9A-Fa-f:.]{2,45}")
    }
}
