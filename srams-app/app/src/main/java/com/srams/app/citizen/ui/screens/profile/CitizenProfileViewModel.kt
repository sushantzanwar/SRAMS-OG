package com.srams.app.citizen.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.citizen.data.api.CitizenDto
import com.srams.app.citizen.data.repo.CitizenAuthRepository
import com.srams.app.citizen.data.repo.CitizenAuthResult
import com.srams.app.citizen.data.repo.CitizenMutationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CitizenProfileUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isUpdatingPassword: Boolean = false,
    val isUpdatingStatus: Boolean = false,
    val isLoggingOut: Boolean = false,
    val loadError: String? = null,
    val citizen: CitizenDto? = null,
    val statusMessage: String? = null,
    val actionError: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val passwordMessage: String? = null,
    val passwordError: String? = null,
    val passwordFieldErrors: Map<String, String> = emptyMap()
)

class CitizenProfileViewModel(
    private val repository: CitizenAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CitizenProfileUiState())
    val uiState: StateFlow<CitizenProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = repository.getProfile()) {
                is CitizenAuthResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadError = null,
                            citizen = result.citizen
                        )
                    }
                }
                is CitizenAuthResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadError = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearProfileFieldError(field: String) {
        _uiState.update {
            it.copy(
                actionError = null,
                statusMessage = null,
                fieldErrors = it.fieldErrors - field
            )
        }
    }

    fun saveProfile(fullName: String, mobileNumber: String, onSuccess: () -> Unit) {
        if (_uiState.value.isSaving) return
        _uiState.update {
            it.copy(
                isSaving = true,
                actionError = null,
                statusMessage = null,
                fieldErrors = emptyMap()
            )
        }
        viewModelScope.launch {
            when (val result = repository.updateProfile(fullName, mobileNumber)) {
                is CitizenMutationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            citizen = result.citizen ?: it.citizen,
                            statusMessage = result.message,
                            actionError = null,
                            fieldErrors = emptyMap()
                        )
                    }
                    onSuccess()
                }
                is CitizenMutationResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            actionError = result.message.takeIf { result.fieldErrors.isEmpty() },
                            fieldErrors = result.fieldErrors
                        )
                    }
                }
            }
        }
    }

    fun clearPasswordFieldError(field: String) {
        _uiState.update {
            it.copy(
                passwordError = null,
                passwordMessage = null,
                passwordFieldErrors = it.passwordFieldErrors - field
            )
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, onSuccess: () -> Unit) {
        if (_uiState.value.isUpdatingPassword) return
        _uiState.update {
            it.copy(
                isUpdatingPassword = true,
                passwordError = null,
                passwordMessage = null,
                passwordFieldErrors = emptyMap()
            )
        }
        viewModelScope.launch {
            when (val result = repository.updatePassword(currentPassword, newPassword)) {
                is CitizenMutationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingPassword = false,
                            passwordMessage = result.message,
                            passwordError = null,
                            passwordFieldErrors = emptyMap()
                        )
                    }
                    onSuccess()
                }
                is CitizenMutationResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingPassword = false,
                            passwordError = result.message.takeIf { result.fieldErrors.isEmpty() },
                            passwordFieldErrors = result.fieldErrors
                        )
                    }
                }
            }
        }
    }

    fun toggleAccountStatus(onDisabled: () -> Unit) {
        val current = _uiState.value.citizen ?: return
        if (_uiState.value.isUpdatingStatus) return
        val nextStatus = if (current.accountStatus.equals("ACTIVE", ignoreCase = true)) {
            "DISABLED"
        } else {
            "ACTIVE"
        }
        _uiState.update { it.copy(isUpdatingStatus = true, actionError = null, statusMessage = null) }
        viewModelScope.launch {
            when (val result = repository.updateAccountStatus(nextStatus)) {
                is CitizenMutationResult.Success -> {
                    val updated = result.citizen ?: current.copy(accountStatus = nextStatus)
                    _uiState.update {
                        it.copy(
                            isUpdatingStatus = false,
                            citizen = updated,
                            statusMessage = result.message
                        )
                    }
                    if (updated.accountStatus.equals("DISABLED", ignoreCase = true)) {
                        onDisabled()
                    }
                }
                is CitizenMutationResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingStatus = false,
                            actionError = result.message
                        )
                    }
                }
            }
        }
    }

    fun logout(onComplete: () -> Unit) {
        if (_uiState.value.isLoggingOut) return
        _uiState.update { it.copy(isLoggingOut = true) }
        viewModelScope.launch {
            repository.logout()
            _uiState.update { it.copy(isLoggingOut = false) }
            onComplete()
        }
    }
}
