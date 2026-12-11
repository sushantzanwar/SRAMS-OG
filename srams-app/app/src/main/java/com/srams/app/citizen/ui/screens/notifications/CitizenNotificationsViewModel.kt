package com.srams.app.citizen.ui.screens.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.citizen.data.api.CitizenNotificationDto
import com.srams.app.citizen.data.repo.CitizenComplaintResult
import com.srams.app.citizen.data.repo.CitizenNotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CitizenNotificationsUiState(
    val isLoading: Boolean = true,
    val isMarkingAll: Boolean = false,
    val errorMessage: String? = null,
    val notifications: List<CitizenNotificationDto> = emptyList(),
    val unreadCount: Int = 0
)

class CitizenNotificationsViewModel(
    private val repository: CitizenNotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CitizenNotificationsUiState())
    val uiState: StateFlow<CitizenNotificationsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.listNotifications()) {
                is CitizenComplaintResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            notifications = result.data.notifications,
                            unreadCount = result.data.unreadCount
                        )
                    }
                }
                is CitizenComplaintResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun markRead(notification: CitizenNotificationDto, onOpenReport: (String) -> Unit) {
        if (!notification.isRead) {
            viewModelScope.launch {
                repository.markRead(notification.notificationId)
                _uiState.update { state ->
                    val updated = state.notifications.map { item ->
                        if (item.notificationId == notification.notificationId) {
                            item.copy(isRead = true)
                        } else item
                    }
                    state.copy(
                        notifications = updated,
                        unreadCount = updated.count { !it.isRead }
                    )
                }
            }
        }
        notification.reportId?.takeIf { it.isNotBlank() }?.let(onOpenReport)
    }

    fun markAllRead() {
        if (_uiState.value.isMarkingAll || _uiState.value.unreadCount == 0) return
        _uiState.update { it.copy(isMarkingAll = true) }
        viewModelScope.launch {
            when (repository.markAllRead()) {
                is CitizenComplaintResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isMarkingAll = false,
                            notifications = state.notifications.map { it.copy(isRead = true) },
                            unreadCount = 0
                        )
                    }
                }
                is CitizenComplaintResult.Failure -> {
                    _uiState.update { it.copy(isMarkingAll = false) }
                }
            }
        }
    }
}
