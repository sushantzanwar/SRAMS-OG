package com.srams.app.citizen.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CitizenRegisterRequestDto(
    @SerialName("full_name") val fullName: String,
    val email: String,
    @SerialName("mobile_number") val mobileNumber: String,
    val password: String
)

@Serializable
data class CitizenLoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class CitizenProfileUpdateRequestDto(
    @SerialName("full_name") val fullName: String,
    @SerialName("mobile_number") val mobileNumber: String
)

@Serializable
data class CitizenPasswordUpdateRequestDto(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_password") val newPassword: String
)

@Serializable
data class CitizenAccountStatusRequestDto(
    @SerialName("account_status") val accountStatus: String
)

@Serializable
data class CitizenSessionInfoDto(
    @SerialName("expires_at") val expiresAt: String = ""
)

@Serializable
data class CitizenDto(
    @SerialName("citizen_id") val citizenId: String = "",
    @SerialName("full_name") val fullName: String = "",
    val email: String = "",
    @SerialName("mobile_number") val mobileNumber: String = "",
    @SerialName("account_status") val accountStatus: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class CitizenAuthResponseDto(
    val success: Boolean = false,
    val authenticated: Boolean = false,
    val message: String? = null,
    @SerialName("csrf_token") val csrfToken: String? = null,
    val session: CitizenSessionInfoDto? = null,
    val citizen: CitizenDto? = null
)

@Serializable
data class CitizenErrorDetailDto(
    val code: String = "",
    val message: String = "",
    val fields: Map<String, String> = emptyMap()
)

@Serializable
data class CitizenErrorResponseDto(
    val success: Boolean = false,
    val authenticated: Boolean = false,
    val error: CitizenErrorDetailDto? = null
)
