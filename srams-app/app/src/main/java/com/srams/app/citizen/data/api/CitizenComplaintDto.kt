package com.srams.app.citizen.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CitizenComplaintCreateRequestDto(
    val title: String,
    val description: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("location_accuracy_m") val locationAccuracyM: Float? = null
)

@Serializable
data class CitizenComplaintAttachmentDto(
    @SerialName("attachment_id") val attachmentId: String = "",
    @SerialName("original_filename") val originalFilename: String = "",
    @SerialName("mime_type") val mimeType: String = "",
    @SerialName("file_size_bytes") val fileSizeBytes: Long = 0L,
    @SerialName("uploaded_at") val uploadedAt: String? = null,
    val url: String = ""
)

@Serializable
data class CitizenComplaintHistoryDto(
    @SerialName("history_id") val historyId: String = "",
    @SerialName("previous_status") val previousStatus: String? = null,
    @SerialName("new_status") val newStatus: String = "",
    @SerialName("changed_by_type") val changedByType: String = "",
    @SerialName("changed_by_id") val changedById: String = "",
    @SerialName("changed_at") val changedAt: String? = null,
    val remarks: String = ""
)

@Serializable
data class CitizenComplaintCommentDto(
    @SerialName("comment_id") val commentId: String = "",
    @SerialName("author_type") val authorType: String = "",
    @SerialName("author_id") val authorId: String = "",
    @SerialName("author_name") val authorName: String = "",
    val message: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class CitizenAiDetectionDto(
    @SerialName("detection_id") val detectionId: String = "",
    @SerialName("damage_type") val damageType: String = "",
    val severity: String = "",
    val confidence: Double = 0.0,
    @SerialName("model_version") val modelVersion: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("official_confirmation_required") val officialConfirmationRequired: Boolean = true
)

@Serializable
data class CitizenComplaintDto(
    @SerialName("report_id") val reportId: String = "",
    @SerialName("citizen_id") val citizenId: String = "",
    val title: String = "",
    val category: String = "other",
    val description: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("location_accuracy_m") val locationAccuracyM: Double? = null,
    @SerialName("road_id") val roadId: String? = null,
    @SerialName("segment_id") val segmentId: String? = null,
    @SerialName("road_name") val roadName: String? = null,
    @SerialName("matching_status") val matchingStatus: String? = null,
    @SerialName("match_distance_m") val matchDistanceM: Double? = null,
    @SerialName("processing_status") val processingStatus: String? = null,
    @SerialName("complaint_status") val complaintStatus: String = "SUBMITTED",
    @SerialName("privacy_status") val privacyStatus: String? = null,
    @SerialName("attachment_count") val attachmentCount: Int = 0,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val attachments: List<CitizenComplaintAttachmentDto> = emptyList(),
    @SerialName("status_history") val statusHistory: List<CitizenComplaintHistoryDto> = emptyList(),
    val comments: List<CitizenComplaintCommentDto> = emptyList(),
    @SerialName("ai_detections") val aiDetections: List<CitizenAiDetectionDto> = emptyList()
)

@Serializable
data class CitizenComplaintListResponseDto(
    val success: Boolean = false,
    val complaints: List<CitizenComplaintDto> = emptyList()
)

@Serializable
data class CitizenComplaintDetailResponseDto(
    val success: Boolean = false,
    val complaint: CitizenComplaintDto? = null
)

@Serializable
data class CitizenComplaintHistoryResponseDto(
    val success: Boolean = false,
    val history: List<CitizenComplaintHistoryDto> = emptyList()
)

@Serializable
data class CitizenComplaintCommentsResponseDto(
    val success: Boolean = false,
    val comments: List<CitizenComplaintCommentDto> = emptyList()
)

@Serializable
data class CitizenCommentCreateRequestDto(
    val message: String
)

@Serializable
data class CitizenCommentCreateResponseDto(
    val success: Boolean = false,
    val comment: CitizenComplaintCommentDto? = null
)
