package com.chillpod.api.pin

import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.*

@Component
class PinHasher {
    private val random = SecureRandom()
    private val hex = HexFormat.of()

    fun newPin(): String = buildString(PIN_LENGTH) {
        repeat(PIN_LENGTH) { append(PIN_ALPHABET[random.nextInt(PIN_ALPHABET.length)]) }
    }

    fun newSalt(): String = hex.formatHex(ByteArray(16).also(random::nextBytes))

    fun hash(salt: String, pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(hex.parseHex(salt))
        digest.update(pin.toByteArray(Charsets.US_ASCII))
        return hex.formatHex(digest.digest())
    }

    private companion object {
        const val PIN_LENGTH = 10
        const val PIN_ALPHABET = "0123456789ABCD"
    }
}