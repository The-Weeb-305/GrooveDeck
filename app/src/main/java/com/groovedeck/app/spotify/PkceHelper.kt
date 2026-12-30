package com.groovedeck.app.spotify

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Pure RFC 7636 OAuth 2.0 PKCE helper using standard java.util.Base64
 * so it runs identically on Android (API 26+) and JVM unit tests.
 */
object PkceHelper {
    private const val UNRESERVED_CHARS =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

    fun generateCodeVerifier(length: Int = 64): String {
        val safeLength = length.coerceIn(43, 128)
        val random = SecureRandom()
        return buildString(safeLength) {
            repeat(safeLength) {
                append(UNRESERVED_CHARS[random.nextInt(UNRESERVED_CHARS.length)])
            }
        }
    }

    fun generateState(length: Int = 24): String {
        val random = SecureRandom()
        val bytes = ByteArray(length)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}
