package com.fairly.app.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted, slow password hashing for the on-device demo accounts.
 *
 * - PBKDF2-HMAC-SHA256 with a random 16-byte salt per password, so identical
 *   passwords never produce identical hashes and rainbow tables are useless.
 * - A high iteration count makes each guess expensive for an attacker.
 * - Comparison is constant-time (MessageDigest.isEqual) to avoid timing leaks.
 * - The plain password is only held in a CharArray that callers can wipe.
 *
 * Cloud accounts never touch this: Firebase hashes passwords server-side (scrypt).
 */
object PasswordHasher {

    const val DEFAULT_ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PREFIX = "pbkdf2_sha256"

    private val random = SecureRandom()

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

    fun hash(
        password: CharArray,
        salt: ByteArray = newSalt(),
        iterations: Int = DEFAULT_ITERATIONS,
    ): String {
        val derived = derive(password, salt, iterations)
        val enc = Base64.getEncoder()
        return "$PREFIX\$$iterations\$${enc.encodeToString(salt)}\$${enc.encodeToString(derived)}"
    }

    fun verify(password: CharArray, stored: String): Boolean {
        val parts = stored.split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val dec = Base64.getDecoder()
        val salt = runCatching { dec.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { dec.decode(parts[3]) }.getOrNull() ?: return false
        val actual = derive(password, salt, iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
