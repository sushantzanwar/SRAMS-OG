package com.srams.app.citizen.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.citizen.data.api.CitizenComplaintDto
import com.srams.app.citizen.data.repo.CitizenAuthRepository
import com.srams.app.citizen.data.repo.CitizenAuthResult
import com.srams.app.citizen.data.repo.CitizenComplaintRepository
import com.srams.app.citizen.data.repo.CitizenComplaintResult
import com.srams.app.citizen.data.repo.CitizenNotificationRepository
import com.srams.app.citizen.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CitizenHomeUiState(
    val citizenName: String = "Citizen",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val complaints: List<CitizenComplaintDto> = emptyList()
)

class CitizenHomeViewModel(
    private val authRepository: CitizenAuthRepository,
    private val complaintRepository: CitizenComplaintRepository,
    private val notificationRepository: CitizenNotificationRepository = AppContainer.citizenNotificationRepository
) : ViewModel() {

    val unreadNotifications: StateFlow<Int> = notificationRepository.unreadCount

    private val _uiState = MutableStateFlow(
        CitizenHomeUiState(
            citizenName = authRepository.currentCitizen?.fullName?.takeIf { it.isNotBlank() } ?: "Citizen"
        )
    )
    val uiState: StateFlow<CitizenHomeUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val name = authRepository.currentCitizen?.fullName?.takeIf { it.isNotBlank() }
                ?: (authRepository.restoreSession() as? CitizenAuthResult.Success)?.citizen?.fullName
                ?: "Citizen"

            notificationRepository.listNotifications()

            when (val result = complaintRepository.listComplaints()) {
                is CitizenComplaintResult.Success -> {
                    _uiState.update {
                        it.copy(
                            citizenName = name,
                            isLoading = false,
                            errorMessage = null,
                            complaints = result.data
                        )
                    }
                }
                is CitizenComplaintResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            citizenName = name,
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}
