package com.srams.app.citizen.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.citizen.data.repo.CitizenAuthRepository
import com.srams.app.citizen.data.repo.CitizenAuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CitizenAuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val fieldErrors: Map<String, String> = emptyMap()
)

class CitizenLoginViewModel(
    private val repository: CitizenAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CitizenAuthUiState())
    val uiState: StateFlow<CitizenAuthUiState> = _uiState.asStateFlow()

    fun clearFieldError(field: String) {
        _uiState.update { state ->
            if (field !in state.fieldErrors && state.errorMessage == null) state
            else state.copy(
                errorMessage = null,
                fieldErrors = state.fieldErrors - field
            )
        }
    }

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        if (_uiState.value.isLoading) return
        _uiState.value = CitizenAuthUiState(isLoading = true)
        viewModelScope.launch {
            when (val result = repository.login(email = email, password = password)) {
                is CitizenAuthResult.Success -> {
                    _uiState.value = CitizenAuthUiState(isLoading = false)
                    onSuccess()
                }
                is CitizenAuthResult.Failure -> {
                    _uiState.value = CitizenAuthUiState(
                        isLoading = false,
                        errorMessage = if (result.fieldErrors.isEmpty()) result.message else null,
                        fieldErrors = result.fieldErrors
                    )
                }
            }
        }
    }
}

class CitizenRegisterViewModel(
    private val repository: CitizenAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CitizenAuthUiState())
    val uiState: StateFlow<CitizenAuthUiState> = _uiState.asStateFlow()

    fun clearFieldError(field: String) {
        _uiState.update { state ->
            if (field !in state.fieldErrors && state.errorMessage == null) state
            else state.copy(
                errorMessage = null,
                fieldErrors = state.fieldErrors - field
            )
        }
    }

    fun register(
        fullName: String,
        email: String,
        mobileNumber: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        if (_uiState.value.isLoading) return
        _uiState.value = CitizenAuthUiState(isLoading = true)
        viewModelScope.launch {
            when (
                val result = repository.register(
                    fullName = fullName,
                    email = email,
                    mobileNumber = mobileNumber,
                    password = password
                )
            ) {
                is CitizenAuthResult.Success -> {
                    _uiState.value = CitizenAuthUiState(isLoading = false)
                    onSuccess()
                }
                is CitizenAuthResult.Failure -> {
                    _uiState.value = CitizenAuthUiState(
                        isLoading = false,
                        errorMessage = result.message.takeIf { result.fieldErrors.isEmpty() },
                        fieldErrors = result.fieldErrors
                    )
                }
            }
        }
    }
}
