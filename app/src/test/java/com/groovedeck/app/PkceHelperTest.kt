package com.groovedeck.app

import com.groovedeck.app.spotify.PkceHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceHelperTest {

    @Test
    fun generateCodeChallenge_matchesRfc7636TestVector() {
        // Official RFC 7636 Appendix B test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, PkceHelper.generateCodeChallenge(verifier))
    }

    @Test
    fun generateCodeVerifier_respectsLengthAndCharset() {
        val verifier = PkceHelper.generateCodeVerifier(64)
        assertEquals(64, verifier.length)
        assertFalse(verifier.contains("="))
        assertTrue(verifier.all { it.isLetterOrDigit() || it in "-._~" })
    }
}
