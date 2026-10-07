package com.victor.mtgcardsearch.common

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class TimeConfig {
    /** UTC, like the dates of the price snapshots (the Scryfall bulk file's updated_at). */
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
