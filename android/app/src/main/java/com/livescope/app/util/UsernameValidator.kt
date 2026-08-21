package com.livescope.app.util

private val USERNAME_REGEX = Regex("^[A-Za-z0-9._]{1,24}$")

sealed interface UsernameValidation {
    data class Valid(val normalized: String) : UsernameValidation
    data class Invalid(val message: String) : UsernameValidation
}

fun normalizeUsername(value: String): UsernameValidation {
    val candidate = value.trim().removePrefix("@").lowercase()
    return if (USERNAME_REGEX.matches(candidate)) {
        UsernameValidation.Valid("@$candidate")
    } else {
        UsernameValidation.Invalid("Use 1–24 letters, numbers, dots, or underscores.")
    }
}
