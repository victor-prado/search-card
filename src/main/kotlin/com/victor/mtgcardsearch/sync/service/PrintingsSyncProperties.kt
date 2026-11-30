package com.victor.mtgcardsearch.sync.service

import org.springframework.boot.context.properties.ConfigurationProperties

/** `printings-sync.*` in application.properties (proposal 015, arquitetura §4.5.4). */
@ConfigurationProperties("printings-sync")
data class PrintingsSyncProperties(
    val enabled: Boolean = true,
)
