package com.srams.app.citizen.ui.screens.complaints

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.citizen.data.api.CitizenComplaintDto
import com.srams.app.citizen.data.repo.CitizenComplaintRepository
import com.srams.app.citizen.data.repo.CitizenComplaintResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CitizenComplaintsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val complaints: List<CitizenComplaintDto> = emptyList()
)

class CitizenComplaintsViewModel(
    private val repository: CitizenComplaintRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CitizenComplaintsUiState())
    val uiState: StateFlow<CitizenComplaintsUiState> = _uiState.asStateFlow()

    init {
        load(isRefresh = false)
    }

    fun load(isRefresh: Boolean = false) {
        _uiState.update {
            it.copy(
                isLoading = !isRefresh && it.complaints.isEmpty(),
                isRefreshing = isRefresh,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            when (val result = repository.listComplaints()) {
                is CitizenComplaintResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            complaints = result.data
                        )
                    }
                }
                is CitizenComplaintResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}
