package com.jungtarot.app.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jungtarot.app.auth.AuthRepository
import com.jungtarot.app.auth.AuthResult
import com.jungtarot.app.auth.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val session: AuthSession? = null,
    val isSigningIn: Boolean = false,
    val error: String? = null
)

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state

    fun signIn(activityContext: Context) {
        if (_state.value.isSigningIn) return
        _state.value = _state.value.copy(isSigningIn = true, error = null)
        viewModelScope.launch {
            _state.value = when (val result = repository.signInWithGoogle(activityContext)) {
                is AuthResult.Success -> AuthUiState(session = result.session)
                is AuthResult.Failure -> AuthUiState(error = result.message)
                AuthResult.Cancelled -> AuthUiState()
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
