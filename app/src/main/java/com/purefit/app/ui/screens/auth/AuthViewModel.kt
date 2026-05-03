package com.purefit.app.ui.screens.auth

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.AuthRepository
import com.purefit.app.data.repository.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    object Success : AuthUiState()
    object SuccessNeedsProfile : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState

    fun register(
        username: String,
        email: String,
        password: String,
        passwordConfirm: String,
        avatarUri: Uri? = null,
        context: Context? = null
    ) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            _uiState.value = when (val result = repository.register(username, email, password, passwordConfirm, avatarUri, context)) {
                is AuthResult.Success -> AuthUiState.SuccessNeedsProfile // new user always needs profile
                is AuthResult.Error -> AuthUiState.Error(result.message)
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            _uiState.value = when (val result = repository.login(email, password)) {
                is AuthResult.Success ->
                    if (result.hasProfile) AuthUiState.Success
                    else AuthUiState.SuccessNeedsProfile
                is AuthResult.Error -> AuthUiState.Error(result.message)
            }
        }
    }

    fun googleLogin(idToken: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            _uiState.value = when (val result = repository.googleLogin(idToken)) {
                is AuthResult.Success ->
                    if (result.hasProfile) AuthUiState.Success
                    else AuthUiState.SuccessNeedsProfile
                is AuthResult.Error -> AuthUiState.Error(result.message)
            }
        }
    }

    fun resetState() {
        _uiState.value = AuthUiState.Idle
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            val repository = AuthRepository(tokenDataStore)
            return AuthViewModel(repository) as T
        }
    }
}
