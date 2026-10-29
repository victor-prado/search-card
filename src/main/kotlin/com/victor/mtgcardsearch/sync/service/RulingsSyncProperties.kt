package com.victor.mtgcardsearch.sync.service

import org.springframework.boot.context.properties.ConfigurationProperties

/** `rulings-sync.*` in application.properties (proposal 007, arquitetura §4.5.3). */
@ConfigurationProperties("rulings-sync")
data class RulingsSyncProperties(
    val enabled: Boolean = true,
)
