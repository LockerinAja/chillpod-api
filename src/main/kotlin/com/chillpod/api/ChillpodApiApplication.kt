package com.chillpod.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class ChillpodApiApplication

fun main(args: Array<String>) {
    runApplication<ChillpodApiApplication>(*args)
}
