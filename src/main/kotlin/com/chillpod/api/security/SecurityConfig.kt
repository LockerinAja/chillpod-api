package com.chillpod.api.security

import com.chillpod.api.config.AppProperties
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val props: AppProperties,
    private val problemHandler: ProblemDetailSecurityHandler,
    @Value($$"${app.docs.public:false}") private val docsPublic: Boolean
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .cors { }
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                if (docsPublic) {
                    auth.requestMatchers(
                        "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/v3/api-docs.yaml"
                    ).permitAll()
                }
                auth.requestMatchers("/api/partner/**").hasRole("PARTNER")
                auth.anyRequest().authenticated()
            }
            .exceptionHandling {
                it.authenticationEntryPoint(problemHandler)
                it.accessDeniedHandler(problemHandler)
            }
            .oauth2ResourceServer { rs ->
                rs.jwt { it.jwtAuthenticationConverter(SupabaseJwtConverter()) }
            }
        return http.build()
    }

    @Bean
    fun jwtDecoder(): JwtDecoder {
        val decoder = NimbusJwtDecoder.withJwkSetUri(props.supabase.jwks)
            .jwsAlgorithms { it.addAll(listOf(SignatureAlgorithm.ES256, SignatureAlgorithm.RS256)) }
            .build()
        val issuer = JwtValidators.createDefaultWithIssuer(props.supabase.issuer)
        val audience = OAuth2TokenValidator<Jwt> { jwt ->
            if ("authenticated" in jwt.audience.orEmpty()) {
                OAuth2TokenValidatorResult.success()
            } else {
                OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "Wrong audience", null))
            }
        }
        decoder.setJwtValidator(DelegatingOAuth2TokenValidator(issuer, audience))
        return decoder
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            allowedOrigins = props.cors.allowedOrigins
                .flatMap { origin -> origin.split(',') }
                .map { origin -> origin.trim() }
                .filter { origin -> origin.isNotEmpty() }
            allowedMethods = props.cors.allowedMethods
            allowedHeaders = listOf("Authorization", "Content-Type", "Accept", "Last-Event-ID")
            maxAge = 3600
        }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", config)
        }
    }
}
