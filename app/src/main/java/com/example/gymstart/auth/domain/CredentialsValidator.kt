package com.example.gymstart.auth.domain

/**
 * Valida correo y contraseña antes de llamar a Firebase, para dar el error en el campo
 * y no gastar una petición de red. Devuelve null si el valor es válido.
 */
object CredentialsValidator {

    const val MIN_PASSWORD = 6

    // Mismo criterio práctico que Patterns.EMAIL_ADDRESS, pero en Kotlin puro para poder probarlo.
    private val EMAIL = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

    fun emailError(email: String): String? = when {
        email.isBlank() -> "Escribe tu correo."
        !EMAIL.matches(email) -> "El correo no es válido (ejemplo: nombre@correo.com)."
        else -> null
    }

    fun passwordError(password: String): String? = when {
        password.isEmpty() -> "Escribe tu contraseña."
        password.length < MIN_PASSWORD -> "Debe tener al menos $MIN_PASSWORD caracteres."
        else -> null
    }
}
