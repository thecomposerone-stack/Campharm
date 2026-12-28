package com.example.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure Kotlin/JDK password hashing and authentication validation utilities.
 * Uses hex encoding instead of java.util.Base64 so it works safely on Android API 24+.
 */
object AuthSecurity {
    const val MAX_FAILED_ATTEMPTS: Int = 5
    const val LOCKOUT_DURATION_MS: Long = 5 * 60 * 1000L // 5 minutes
    const val MIN_PASSWORD_LENGTH: Int = 8
    const val MIN_USERNAME_LENGTH: Int = 3
    const val MAX_USERNAME_LENGTH: Int = 32

    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256
    private const val DEFAULT_ITERATIONS = 120_000
    private const val TAG_SHA256 = "pbkdf2-sha256"
    private const val TAG_SHA1 = "pbkdf2-sha1"
    private const val ALG_SHA256 = "PBKDF2WithHmacSHA256"
    private const val ALG_SHA1 = "PBKDF2WithHmacSHA1"

    private val secureRandom = SecureRandom()

    fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    fun validateUsername(raw: String): ValidationResult {
        val normalized = normalizeUsername(raw)
        if (normalized.length < MIN_USERNAME_LENGTH) {
            return ValidationResult.Invalid("اسم المستخدم يجب أن يكون $MIN_USERNAME_LENGTH أحرف على الأقل")
        }
        if (normalized.length > MAX_USERNAME_LENGTH) {
            return ValidationResult.Invalid("اسم المستخدم طويل جداً (الحد الأقصى $MAX_USERNAME_LENGTH حرفاً)")
        }
        if (!normalized.all { it.isLetterOrDigit() || it in "._-" }) {
            return ValidationResult.Invalid("يُسمح فقط بالأحرف والأرقام والرموز ( . _ - ) في اسم المستخدم")
        }
        return ValidationResult.Valid
    }

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        val hasMinLength = password.length >= MIN_PASSWORD_LENGTH
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() }
        val isLong = password.length >= 12
        val score = listOf(hasMinLength, hasLetter, hasDigit, hasSymbol || isLong).count { it }
        return PasswordStrength(
            hasMinLength = hasMinLength,
            hasLetter = hasLetter,
            hasDigit = hasDigit,
            hasExtraComplexity = hasSymbol || isLong,
            score = score,
        )
    }

    fun validateStrongPassword(password: String): ValidationResult {
        val strength = evaluatePasswordStrength(password)
        if (!strength.hasMinLength) {
            return ValidationResult.Invalid("كلمة المرور يجب أن تتكون من $MIN_PASSWORD_LENGTH أحرف على الأقل")
        }
        if (!strength.hasLetter || !strength.hasDigit) {
            return ValidationResult.Invalid("كلمة المرور يجب أن تحتوي على أحرف وأرقام معاً")
        }
        return ValidationResult.Valid
    }

    fun hashPassword(password: CharArray, iterations: Int = DEFAULT_ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val (tag, alg) = resolvePreferredAlgorithm()
        val derived = deriveKey(password, salt, iterations, alg)
        return "$tag$$iterations$${salt.toHex()}$${derived.toHex()}"
    }

    fun hashPassword(password: String, iterations: Int = DEFAULT_ITERATIONS): String {
        val chars = password.toCharArray()
        return try {
            hashPassword(chars, iterations)
        } finally {
            chars.fill('\u0000')
        }
    }

    fun verifyPassword(password: String, storedEncoded: String): Boolean {
        val parts = storedEncoded.split('$')
        if (parts.size != 4) return false
        val tag = parts[0]
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 10_000..1_000_000 } ?: return false
        val salt = parts[2].fromHexOrNull() ?: return false
        val expected = parts[3].fromHexOrNull() ?: return false
        if (salt.size < 8 || expected.isEmpty()) return false

        val alg = when (tag) {
            TAG_SHA256 -> ALG_SHA256
            TAG_SHA1 -> ALG_SHA1
            else -> return false
        }

        val chars = password.toCharArray()
        return try {
            val actual = deriveKey(chars, salt, iterations, alg)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        } finally {
            chars.fill('\u0000')
        }
    }

    fun isAccountLocked(lockedUntilMillis: Long, nowMillis: Long): Boolean =
        lockedUntilMillis > nowMillis

    fun remainingLockSeconds(lockedUntilMillis: Long, nowMillis: Long): Long {
        val diff = lockedUntilMillis - nowMillis
        if (diff <= 0L) return 0L
        return (diff + 999L) / 1000L
    }

    fun computeFailedAttemptState(
        currentFailedAttempts: Int,
        nowMillis: Long,
    ): FailedAttemptOutcome {
        val nextCount = currentFailedAttempts + 1
        return if (nextCount >= MAX_FAILED_ATTEMPTS) {
            FailedAttemptOutcome(
                failedAttempts = nextCount,
                lockedUntilMillis = nowMillis + LOCKOUT_DURATION_MS,
                justLocked = true,
            )
        } else {
            FailedAttemptOutcome(
                failedAttempts = nextCount,
                lockedUntilMillis = 0L,
                justLocked = false,
            )
        }
    }

    private fun resolvePreferredAlgorithm(): Pair<String, String> {
        return try {
            SecretKeyFactory.getInstance(ALG_SHA256)
            TAG_SHA256 to ALG_SHA256
        } catch (_: Exception) {
            TAG_SHA1 to ALG_SHA1
        }
    }

    private fun deriveKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        algorithm: String,
    ): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String {
        val hexChars = "0123456789abcdef"
        val out = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0 || isEmpty()) return null
        val out = ByteArray(length / 2)
        for (i in out.indices) {
            val hi = Character.digit(this[i * 2], 16)
            val lo = Character.digit(this[i * 2 + 1], 16)
            if (hi == -1 || lo == -1) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

data class PasswordStrength(
    val hasMinLength: Boolean,
    val hasLetter: Boolean,
    val hasDigit: Boolean,
    val hasExtraComplexity: Boolean,
    val score: Int,
) {
    val meetsMinimum: Boolean get() = hasMinLength && hasLetter && hasDigit
}

data class FailedAttemptOutcome(
    val failedAttempts: Int,
    val lockedUntilMillis: Long,
    val justLocked: Boolean,
)
