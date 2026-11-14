package com.neonnoir.domain.auth

import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Totp {

    const val DIGITS = 6
    const val PERIOD_SECONDS = 30L
    private const val SECRET_BYTES = 20

    // Makes a fresh random 160-bit secret, Base32-encoded the way authenticator apps expect
    fun newSecret(random: SecureRandom = SecureRandom()): String =
        Base32.encode(ByteArray(SECRET_BYTES).also { random.nextBytes(it) })

    // Returns the 30-second time step a moment falls in
    fun step(epochMillis: Long): Long = epochMillis / 1000 / PERIOD_SECONDS

    // Computes the RFC 6238 code (HMAC-SHA1, dynamic truncation) for one time step
    fun code(secret: ByteArray, step: Long, digits: Int = DIGITS): String {
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(secret, "HmacSHA1")) }
        val hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array())
        val offset = hash.last().toInt() and 0x0f
        val binary = ((hash[offset].toInt() and 0x7f) shl 24) or
            ((hash[offset + 1].toInt() and 0xff) shl 16) or
            ((hash[offset + 2].toInt() and 0xff) shl 8) or
            (hash[offset + 3].toInt() and 0xff)
        var modulo = 1
        repeat(digits) { modulo *= 10 }
        return (binary % modulo).toString().padStart(digits, '0')
    }

    // Finds which time step a typed code belongs to, allowing one step of clock drift each way; null if none match
    fun matchStep(secretBase32: String, typed: String, nowMillis: Long, window: Int = 1): Long? {
        val clean = typed.filter { !it.isWhitespace() }
        if (clean.length != DIGITS || !clean.all { it.isDigit() }) return null
        val secret = Base32.decode(secretBase32)
        val now = step(nowMillis)
        return (-window..window).map { now + it }.firstOrNull { constantTimeEquals(code(secret, it), clean) }
    }

    // Builds the otpauth:// link that the QR code carries
    fun uri(secretBase32: String, account: String, issuer: String): String {
        val label = enc("$issuer:$account")
        return "otpauth://totp/$label?secret=$secretBase32&issuer=${enc(issuer)}" +
            "&algorithm=SHA1&digits=$DIGITS&period=$PERIOD_SECONDS"
    }

    // URL-encodes a label part with %20 for spaces
    private fun enc(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    // Compares two codes without leaking where they differ through timing
    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }
}

object Base32 {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    // Encodes bytes as RFC 4648 Base32 without padding
    fun encode(bytes: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                out.append(ALPHABET[(buffer shr (bits - 5)) and 31])
                bits -= 5
            }
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }

    // Decodes Base32, ignoring case, spaces and padding
    fun decode(text: String): ByteArray {
        val clean = text.uppercase().filter { it != '=' && !it.isWhitespace() }
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (c in clean) {
            val value = ALPHABET.indexOf(c)
            require(value >= 0) { "Not a Base32 character: $c" }
            buffer = (buffer shl 5) or value
            bits += 5
            if (bits >= 8) {
                out.write((buffer shr (bits - 8)) and 0xff)
                bits -= 8
            }
        }
        return out.toByteArray()
    }
}
