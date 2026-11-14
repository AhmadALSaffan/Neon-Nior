package com.neonnoir.auth

import com.neonnoir.domain.auth.Base32
import com.neonnoir.domain.auth.Totp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class TotpTest {

    private val rfcSecret = "12345678901234567890".toByteArray()
    private val rfcSecretBase32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    // RFC 6238 appendix B, SHA-1 column (8 digits)
    @Test
    fun matchesRfc6238TestVectors() {
        val vectors = mapOf(
            59L to "94287082",
            1111111109L to "07081804",
            1111111111L to "14050471",
            1234567890L to "89005924",
            2000000000L to "69279037",
            20000000000L to "65353130"
        )
        vectors.forEach { (seconds, expected) ->
            assertEquals(expected, Totp.code(rfcSecret, seconds / Totp.PERIOD_SECONDS, digits = 8))
        }
    }

    @Test
    fun base32MatchesKnownEncodingAndRoundTrips() {
        assertEquals(rfcSecretBase32, Base32.encode(rfcSecret))
        assertArrayEquals(rfcSecret, Base32.decode(rfcSecretBase32.lowercase()))
        val random = ByteArray(20).also { SecureRandom().nextBytes(it) }
        assertArrayEquals(random, Base32.decode(Base32.encode(random)))
    }

    @Test
    fun acceptsCurrentAndNeighbourStepsOnly() {
        val now = 1_700_000_000_000L
        val step = Totp.step(now)
        val current = Totp.code(rfcSecret, step)
        val previous = Totp.code(rfcSecret, step - 1)
        val tooOld = Totp.code(rfcSecret, step - 2)
        assertEquals(step, Totp.matchStep(rfcSecretBase32, current, now))
        assertEquals(step - 1, Totp.matchStep(rfcSecretBase32, previous, now))
        if (tooOld != current && tooOld != previous && tooOld != Totp.code(rfcSecret, step + 1)) {
            assertNull(Totp.matchStep(rfcSecretBase32, tooOld, now))
        }
    }

    @Test
    fun rejectsMalformedCodesAndAllowsSpaces() {
        val now = 1_700_000_000_000L
        val current = Totp.code(rfcSecret, Totp.step(now))
        assertNull(Totp.matchStep(rfcSecretBase32, "12a456", now))
        assertNull(Totp.matchStep(rfcSecretBase32, "12345", now))
        assertEquals(Totp.step(now), Totp.matchStep(rfcSecretBase32, current.substring(0, 3) + " " + current.substring(3), now))
    }

    @Test
    fun newSecretIs160BitsAndUriIsWellFormed() {
        val secret = Totp.newSecret()
        assertEquals(20, Base32.decode(secret).size)
        val uri = Totp.uri(secret, "me@example.com", "Neon Noir")
        assertTrue(uri.startsWith("otpauth://totp/Neon%20Noir%3Ame%40example.com?secret=$secret"))
        assertTrue(uri.contains("issuer=Neon%20Noir"))
        assertTrue(uri.contains("digits=6") && uri.contains("period=30"))
    }
}
