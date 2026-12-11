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

data class CitizenComplaintDetailUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val complaint: CitizenComplaintDto? = null,
    val isPostingComment: Boolean = false,
    val commentError: String? = null
)

class CitizenComplaintDetailViewModel(
    private val reportId: String,
    private val repository: CitizenComplaintRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CitizenComplaintDetailUiState())
    val uiState: StateFlow<CitizenComplaintDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.getComplaintDetail(reportId)) {
                is CitizenComplaintResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            complaint = result.data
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

    fun clearCommentError() {
        _uiState.update { it.copy(commentError = null) }
    }

    fun postComment(message: String, onSuccess: () -> Unit) {
        val trimmed = message.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(commentError = "Enter at least 2 characters.") }
            return
        }
        if (_uiState.value.isPostingComment) return
        _uiState.update { it.copy(isPostingComment = true, commentError = null) }
        viewModelScope.launch {
            when (val result = repository.addComment(reportId, trimmed)) {
                is CitizenComplaintResult.Success -> {
                    _uiState.update { state ->
                        val current = state.complaint
                        state.copy(
                            isPostingComment = false,
                            commentError = null,
                            complaint = current?.copy(comments = current.comments + result.data)
                        )
                    }
                    onSuccess()
                }
                is CitizenComplaintResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isPostingComment = false,
                            commentError = result.fieldErrors["message"] ?: result.message
                        )
                    }
                }
            }
        }
    }
}
