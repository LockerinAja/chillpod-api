package com.chillpod.api.security

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.*

@Tag(name = "Meta")
@RestController
@RequestMapping("/api/me")
class MeController {

    @Operation(operationId = "getMe", summary = "Identity of the caller")
    @GetMapping
    fun me(user: CurrentUser) = MeResponse(user.id, user.role.name.lowercase(), user.isAnonymous)
}

data class MeResponse(val userId: UUID, val role: String, val isAnonymous: Boolean)