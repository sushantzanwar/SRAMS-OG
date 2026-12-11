package com.srams.app.citizen.data.api

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT

interface CitizenAuthApi {
    @POST("api/citizen/auth/register")
    suspend fun register(@Body body: CitizenRegisterRequestDto): CitizenAuthResponseDto

    @POST("api/citizen/auth/login")
    suspend fun login(@Body body: CitizenLoginRequestDto): CitizenAuthResponseDto

    @GET("api/citizen/auth/me")
    suspend fun me(): CitizenAuthResponseDto

    @POST("api/citizen/auth/logout")
    suspend fun logout(@Header("X-CSRF-Token") csrfToken: String): CitizenAuthResponseDto

    @GET("api/citizen/profile")
    suspend fun getProfile(): CitizenAuthResponseDto

    @PUT("api/citizen/profile")
    suspend fun updateProfile(
        @Header("X-CSRF-Token") csrfToken: String,
        @Body body: CitizenProfileUpdateRequestDto
    ): CitizenAuthResponseDto

    @PUT("api/citizen/profile/password")
    suspend fun updatePassword(
        @Header("X-CSRF-Token") csrfToken: String,
        @Body body: CitizenPasswordUpdateRequestDto
    ): CitizenAuthResponseDto

    @PATCH("api/citizen/profile/status")
    suspend fun updateAccountStatus(
        @Header("X-CSRF-Token") csrfToken: String,
        @Body body: CitizenAccountStatusRequestDto
    ): CitizenAuthResponseDto
}
