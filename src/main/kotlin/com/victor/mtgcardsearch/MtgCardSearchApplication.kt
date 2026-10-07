package com.victor.mtgcardsearch

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class MtgCardSearchApplication

fun main(args: Array<String>) {
	runApplication<MtgCardSearchApplication>(*args)
}
