package com.chillpod.api.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app")
data class AppProperties(
    val cors: Cors,
    val supabase: Supabase
) {
    data class Cors(val allowedOrigins: List<String>, val allowedMethods: List<String>)
    data class Supabase(val issuer: String, val jwks: String)
}