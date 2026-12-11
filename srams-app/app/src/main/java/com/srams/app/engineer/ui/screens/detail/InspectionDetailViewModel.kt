package com.srams.app.engineer.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.srams.app.engineer.data.api.EngineerInspectionFormClient
import com.srams.app.engineer.data.api.InspectionDetailResult
import com.srams.app.engineer.data.mock.InspectionDetailPhoto
import com.srams.app.engineer.data.mock.InspectionDetailRecord
import com.srams.app.engineer.data.mock.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class InspectionDetailViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<UiState<InspectionDetailRecord>>(UiState.Loading)
    val uiState: StateFlow<UiState<InspectionDetailRecord>> = _uiState.asStateFlow()

    private val _unauthorized = MutableStateFlow(false)
    val unauthorized: StateFlow<Boolean> = _unauthorized.asStateFlow()

    fun loadInspection(inspectionId: String) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            when (val res = EngineerInspectionFormClient.getInspection(inspectionId)) {
                is InspectionDetailResult.Unauthorized -> _unauthorized.value = true
                is InspectionDetailResult.Failure -> _uiState.value = UiState.Error(res.message)
                is InspectionDetailResult.Success -> {
                    val d = res.inspection
                    _uiState.value = UiState.Success(
                        InspectionDetailRecord(
                            inspectionId = d.inspectionId,
                            assignmentId = d.assignmentId,
                            status = d.status,
                            inspectionDate = d.inspectionDate,
                            inspectionTime = d.inspectionTime,
                            submittedAt = null,
                            engineerName = d.engineerName,
                            engineerId = d.engineerId,
                            departmentName = d.departmentName,
                            departmentId = "",
                            roadId = d.roadId,
                            roadName = d.roadName.takeIf { it.isNotBlank() },
                            roadLocation = d.roadLocation,
                            additionalLocationDetails = d.additionalLocationDetails.takeIf { it.isNotBlank() },
                            photographs = d.photographs.map { p ->
                                val kb = (p.fileSizeBytes / 1024L).coerceAtLeast(1L)
                                InspectionDetailPhoto(
                                    photoId = p.photoId,
                                    originalFilename = p.originalFilename,
                                    width = 0,
                                    height = 0,
                                    fileSizeLabel = "${kb} KB",
                                    uploadedAt = ""
                                )
                            },
                            isDamagePresent = d.isDamagePresent == true,
                            damageTypes = d.damageTypes,
                            otherDamageType = d.otherDamageType.takeIf { it.isNotBlank() },
                            damageSeverity = d.damageSeverity.takeIf { it.isNotBlank() },
                            damageRemarks = d.damageRemarks.takeIf { it.isNotBlank() },
                            safetyCondition = d.safetyCondition,
                            safetyHazards = d.safetyHazards,
                            otherSafetyHazard = d.otherSafetyHazard.takeIf { it.isNotBlank() },
                            safetyRemarks = d.safetyRemarks.takeIf { it.isNotBlank() },
                            proposedMaintenanceAction = d.proposedMaintenanceAction,
                            otherMaintenanceAction = d.otherMaintenanceAction.takeIf { it.isNotBlank() },
                            proposedMaintenanceDeadline = d.proposedMaintenanceDeadline.takeIf { it.isNotBlank() },
                            maintenanceRemarks = d.maintenanceRemarks.takeIf { it.isNotBlank() },
                            recommendedPriority = d.recommendedPriority,
                            priorityJustification = d.priorityJustification
                        )
                    )
                }
            }
        }
    }
}
