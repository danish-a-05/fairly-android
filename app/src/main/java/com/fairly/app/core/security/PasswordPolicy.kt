package com.fairly.app.core.security

/**
 * Password rules shown live while the user types (Nielsen: error prevention,
 * and visibility of system status). Follows NIST SP 800-63B in spirit: favour
 * length, block known-common passwords, don't force odd composition rules on long ones.
 */
object PasswordPolicy {

    const val MIN_LENGTH = 10
    private const val LONG_PASSPHRASE = 16

    // A tiny sample. A real release would check against a breached-password list
    // (e.g. the Have I Been Pwned k-anonymity range API) on the server side.
    private val common = setOf(
        "password", "password1", "password123", "1234567890", "qwertyuiop",
        "iloveyou123", "letmein123", "football123", "welcome123", "abc1234567",
        "passw0rd123", "qwerty12345", "dublin2024", "dublin2025", "dublin2026",
    )

    data class Rule(val label: String, val met: Boolean)

    data class Result(val rules: List<Rule>, val strength: Strength) {
        val isAcceptable: Boolean get() = rules.all { it.met }
    }

    enum class Strength(val label: String, val level: Int) {
        Empty("", 0), Weak("Weak", 1), Fair("Fair", 2), Good("Good", 3), Strong("Strong", 4)
    }

    fun evaluate(password: String, email: String = ""): Result {
        val classes = listOf(
            password.any { it.isLowerCase() },
            password.any { it.isUpperCase() },
            password.any { it.isDigit() },
            password.any { !it.isLetterOrDigit() },
        ).count { it }
        val emailName = email.substringBefore('@').lowercase()

        val rules = listOf(
            Rule("At least $MIN_LENGTH characters", password.length >= MIN_LENGTH),
            Rule(
                "Mix of letters, numbers or symbols",
                classes >= 3 || password.length >= LONG_PASSPHRASE
            ),
            Rule(
                "Not a common password or your email",
                password.isNotEmpty() &&
                    password.lowercase() !in common &&
                    (emailName.length < 3 || !password.lowercase().contains(emailName))
            ),
        )

        val strength = when {
            password.isEmpty() -> Strength.Empty
            rules.count { it.met } < 3 -> Strength.Weak
            password.length >= LONG_PASSPHRASE && classes >= 3 -> Strength.Strong
            password.length >= 13 || classes == 4 -> Strength.Good
            else -> Strength.Fair
        }
        return Result(rules, strength)
    }

    private val emailRegex = Regex("""^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$""")
    fun isValidEmail(email: String) = emailRegex.matches(email.trim())
}
