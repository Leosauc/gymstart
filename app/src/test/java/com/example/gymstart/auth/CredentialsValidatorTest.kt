package com.example.gymstart.auth

import com.example.gymstart.auth.domain.CredentialsValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CredentialsValidatorTest {

    @Test
    fun `correo valido`() {
        assertNull(CredentialsValidator.emailError("leo.ramos@gmail.com"))
        assertNull(CredentialsValidator.emailError("a+gym@alumno.ipn.mx"))
    }

    @Test
    fun `correo vacio o sin arroba o sin dominio`() {
        assertEquals("Escribe tu correo.", CredentialsValidator.emailError(""))
        listOf("correo", "correo@", "correo@gmail", "@gmail.com", "co rreo@gmail.com").forEach {
            assertNotNull("debió rechazar '$it'", CredentialsValidator.emailError(it))
        }
    }

    @Test
    fun `contrasena corta o vacia`() {
        assertEquals("Escribe tu contraseña.", CredentialsValidator.passwordError(""))
        assertEquals("Debe tener al menos 6 caracteres.", CredentialsValidator.passwordError("12345"))
        assertNull(CredentialsValidator.passwordError("123456"))
    }
}
