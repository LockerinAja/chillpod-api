package com.chillpod.api.mqtt

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.mqtt")
data class MqttProperties(
    val url: String,
    val username: String,
    val password: String,
    val clientId: String,
)
