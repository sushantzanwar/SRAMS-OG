package com.srams.app.engineer.ui.screens.inspections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.engineer.data.api.EngineerAssignmentsResult
import com.srams.app.engineer.data.api.EngineerInspectionsClient
import com.srams.app.engineer.data.mock.InspectionAssignment
import com.srams.app.engineer.data.mock.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MyScheduledInspectionsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<UiState<List<InspectionAssignment>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<InspectionAssignment>>> = _uiState.asStateFlow()

    private val _unauthorized = MutableStateFlow(false)
    val unauthorized: StateFlow<Boolean> = _unauthorized.asStateFlow()

    init {
        loadScheduled()
    }

    fun loadScheduled() {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            when (val res = EngineerInspectionsClient.listAssignments()) {
                is EngineerAssignmentsResult.Unauthorized -> _unauthorized.value = true
                is EngineerAssignmentsResult.Failure -> _uiState.value = UiState.Error(res.message)
                is EngineerAssignmentsResult.Success -> {
                    val items = res.assignments
                    _uiState.value = if (items.isEmpty()) {
                        UiState.Empty(
                            title = "No scheduled inspections assigned",
                            message = "You currently have no scheduled inspections assigned by the Administration Department."
                        )
                    } else {
                        UiState.Success(items)
                    }
                }
            }
        }
    }
}
