package com.victor.mtgcardsearch.sync.client

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/** `exchange-rate-sync.*` in application.properties (proposal 009, arquitetura §4.5.2). */
@ConfigurationProperties("exchange-rate-sync")
data class ExchangeRateSyncProperties(
    val enabled: Boolean = true,
    val baseUrl: String = "https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata",
    val userAgent: String,
    val timeout: Duration = Duration.ofSeconds(20),
    /** On an empty table, fetch the rates of this many days back: the newest one is enough, a week covers holidays. */
    val lookBack: Duration = Duration.ofDays(7),
)
