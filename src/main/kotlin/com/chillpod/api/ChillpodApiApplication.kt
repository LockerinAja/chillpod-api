package com.chillpod.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class ChillpodApiApplication

fun main(args: Array<String>) {
    runApplication<ChillpodApiApplication>(*args)
}
