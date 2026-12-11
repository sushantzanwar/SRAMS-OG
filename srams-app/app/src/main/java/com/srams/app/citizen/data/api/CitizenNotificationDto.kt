package com.srams.app.citizen.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CitizenNotificationDto(
    @SerialName("notification_id") val notificationId: String = "",
    @SerialName("report_id") val reportId: String? = null,
    @SerialName("notification_type") val notificationType: String = "",
    val title: String = "",
    val message: String = "",
    @SerialName("action_url") val actionUrl: String? = null,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("read_at") val readAt: String? = null
)

@Serializable
data class CitizenNotificationListResponseDto(
    val success: Boolean = false,
    val notifications: List<CitizenNotificationDto> = emptyList(),
    @SerialName("unread_count") val unreadCount: Int = 0
)

@Serializable
data class CitizenNotificationReadResponseDto(
    val success: Boolean = false,
    val notification: CitizenNotificationDto? = null
)

@Serializable
data class CitizenNotificationReadAllResponseDto(
    val success: Boolean = false,
    @SerialName("updated_count") val updatedCount: Int = 0
)
