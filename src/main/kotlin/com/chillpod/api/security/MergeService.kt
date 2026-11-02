package com.chillpod.api.security

import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.common.ApiException
import com.chillpod.api.common.ErrorCode
import jakarta.validation.constraints.NotBlank
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.stereotype.Service
import java.util.*

data class MergeRequest(@field:NotBlank val guestAccessToken: String)

data class MergeResponse(val moved: Int)

@Service
class MergeService(
    private val jwtDecoder: JwtDecoder,
    private val bookings: BookingRepository,
) {
    fun merge(caller: CurrentUser, guestToken: String): MergeResponse {
        if (caller.isAnonymous) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "Target account must be signed in")
        }
        val guestId = guestId(guestToken)
        if (guestId == caller.id) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "Guest and account are the same user")
        }
        return MergeResponse(bookings.reassignUser(guestId, caller.id))
    }

    private fun guestId(token: String): UUID {
        val jwt: Jwt = try {
            jwtDecoder.decode(token)
        } catch (e: JwtException) {
            throw invalidGuestToken()
        }
        if (jwt.claims["is_anonymous"] != true) throw invalidGuestToken()
        return try {
            UUID.fromString(jwt.subject)
        } catch (e: IllegalArgumentException) {
            throw invalidGuestToken()
        }
    }

    private fun invalidGuestToken() =
        ApiException(ErrorCode.INVALID_GUEST_TOKEN, "Guest token is invalid, expired or not anonymous")
}