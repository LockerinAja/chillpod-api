package com.chillpod.api.security

import org.springframework.core.MethodParameter
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer
import java.util.*

data class CurrentUser(
    val id: UUID,
    val role: Role,
    val isAnonymous: Boolean
) {
    enum class Role { USER, PARTNER }

    companion object {
        fun from(jwt: Jwt) = CurrentUser(
            id = UUID.fromString(jwt.subject),
            role = roleOf(jwt),
            isAnonymous = jwt.getClaimAsBoolean("is_anonymous") ?: false
        )

        fun roleOf(jwt: Jwt): Role {
            val role = jwt.getClaimAsMap("app_metadata")?.get("role") as? String
            return if (role == "partner") Role.PARTNER else Role.USER
        }
    }
}

@Component
class CurrentUserArgumentResolver : HandlerMethodArgumentResolver {

    override fun supportsParameter(parameter: MethodParameter) =
        parameter.parameterType == CurrentUser::class.java

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?
    ): Any {
        val auth = webRequest.userPrincipal as JwtAuthenticationToken
        return CurrentUser.from(auth.token)
    }
}