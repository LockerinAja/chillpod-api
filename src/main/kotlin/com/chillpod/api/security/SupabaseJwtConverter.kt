package com.chillpod.api.security

import org.springframework.core.convert.converter.Converter
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

class SupabaseJwtConverter : Converter<Jwt, AbstractAuthenticationToken> {

    override fun convert(source: Jwt): AbstractAuthenticationToken {
        val role = CurrentUser.roleOf(source)
        val authorities = listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        val name = requireNotNull(source.subject) { "JWT has no subject" }
        return JwtAuthenticationToken(source, authorities, name)
    }
}