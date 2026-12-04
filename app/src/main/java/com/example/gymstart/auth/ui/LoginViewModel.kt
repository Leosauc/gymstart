package com.example.gymstart.auth.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.auth.domain.CredentialsValidator
import com.example.gymstart.core.util.Result
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isRegister: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(v: String) = _state.update { it.copy(email = v.trim(), error = null, emailError = null) }
    fun onPasswordChange(v: String) = _state.update { it.copy(password = v, error = null, passwordError = null) }
    fun toggleMode() = _state.update { it.copy(isRegister = !it.isRegister, error = null) }

    fun submit() {
        val s = _state.value
        val emailError = CredentialsValidator.emailError(s.email)
        val passwordError = CredentialsValidator.passwordError(s.password)
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = if (s.isRegister) authRepository.register(s.email, s.password)
            else authRepository.signIn(s.email, s.password)
            _state.update {
                it.copy(loading = false, error = (result as? Result.Error)?.message)
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = authRepository.signInWithGoogle(activityContext)
            _state.update { it.copy(loading = false, error = (result as? Result.Error)?.message) }
        }
    }

    fun continueAsGuest() = authRepository.continueAsGuest()
}
