package com.chillpod.api.mqtt

import org.springframework.boot.health.contributor.Health
import org.springframework.boot.health.contributor.HealthIndicator
import org.springframework.stereotype.Component

@Component
class MqttHealthIndicator(private val connection: MqttConnection) : HealthIndicator {

    override fun health(): Health =
        if (connection.connected) {
            Health.up().build()
        } else {
            Health.down().withDetail("state", connection.stateName).build()
        }
}
