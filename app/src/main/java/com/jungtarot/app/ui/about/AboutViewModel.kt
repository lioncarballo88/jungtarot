package com.jungtarot.app.ui.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jungtarot.app.auth.AccountDeletionResult
import com.jungtarot.app.auth.AccountDeletionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AboutUiState(
    val isDeletingAccount: Boolean = false,
    val deleteError: String? = null,
    val accountDeleted: Boolean = false
)

class AboutViewModel(
    private val tokenProvider: suspend () -> String? = { null },
    private val service: AccountDeletionService = AccountDeletionService()
) : ViewModel() {

    private val _state = MutableStateFlow(AboutUiState())
    val state: StateFlow<AboutUiState> = _state

    fun deleteAccount() {
        val current = _state.value
        if (current.isDeletingAccount || current.accountDeleted) return
        _state.value = current.copy(isDeletingAccount = true, deleteError = null)

        viewModelScope.launch {
            val token = tokenProvider()
            if (token == null) {
                _state.value = _state.value.copy(
                    isDeletingAccount = false,
                    deleteError = "Tu sesión expiró. Vuelve a iniciar sesión e inténtalo de nuevo."
                )
                return@launch
            }
            _state.value = when (val result = service.deleteAccount(token)) {
                AccountDeletionResult.Success ->
                    _state.value.copy(isDeletingAccount = false, accountDeleted = true)
                is AccountDeletionResult.Failure ->
                    _state.value.copy(isDeletingAccount = false, deleteError = result.message)
            }
        }
    }
}
