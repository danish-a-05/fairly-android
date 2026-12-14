package com.fairly.app

import com.fairly.app.core.money.Money
import com.fairly.app.core.security.PasswordHasher
import com.fairly.app.core.security.PasswordPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {

    // Low iteration count keeps tests fast; production uses DEFAULT_ITERATIONS.
    private val fast = 1_000

    @Test fun `correct password verifies, wrong one does not`() {
        val stored = PasswordHasher.hash("correct horse battery".toCharArray(), iterations = fast)
        assertTrue(PasswordHasher.verify("correct horse battery".toCharArray(), stored))
        assertFalse(PasswordHasher.verify("correct horse batterz".toCharArray(), stored))
    }

    @Test fun `same password hashes differently each time (salted)`() {
        val a = PasswordHasher.hash("same-password-123".toCharArray(), iterations = fast)
        val b = PasswordHasher.hash("same-password-123".toCharArray(), iterations = fast)
        assertNotEquals(a, b)
    }

    @Test fun `stored hash never contains the password`() {
        val stored = PasswordHasher.hash("VisibleSecret99".toCharArray(), iterations = fast)
        assertFalse(stored.contains("VisibleSecret99"))
    }

    @Test fun `malformed hashes are rejected not crashed on`() {
        assertFalse(PasswordHasher.verify("x".toCharArray(), "garbage"))
        assertFalse(PasswordHasher.verify("x".toCharArray(), "pbkdf2_sha256\$abc\$!!\$!!"))
    }

    @Test fun `password policy`() {
        assertFalse(PasswordPolicy.evaluate("short1A").isAcceptable)
        assertFalse(PasswordPolicy.evaluate("password123").isAcceptable)
        assertFalse(PasswordPolicy.evaluate("danish2026!X", email = "danish@example.com").isAcceptable)
        assertTrue(PasswordPolicy.evaluate("Liffey-Walk-42").isAcceptable)
        assertTrue(PasswordPolicy.evaluate("three long lowercase words").isAcceptable)
    }

    @Test fun `email validation`() {
        assertTrue(PasswordPolicy.isValidEmail("c23337661@mytudublin.ie"))
        assertFalse(PasswordPolicy.isValidEmail("not-an-email"))
        assertFalse(PasswordPolicy.isValidEmail("a@b"))
    }

    @Test fun `money parsing`() {
        assertEquals(1250L, Money.parse("12.5")?.cents)
        assertEquals(1250L, Money.parse("€12,50")?.cents)
        assertEquals(1200L, Money.parse("12")?.cents)
        assertNull(Money.parse("12.345"))
        assertNull(Money.parse("abc"))
    }
}
