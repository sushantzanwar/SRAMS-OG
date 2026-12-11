package com.srams.app.citizen.data.api

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface CitizenComplaintApi {
    @POST("api/citizen/complaints")
    suspend fun submitComplaint(
        @Header("X-CSRF-Token") csrfToken: String,
        @Body body: CitizenComplaintCreateRequestDto
    ): CitizenComplaintDetailResponseDto

    @Multipart
    @POST("api/citizen/complaints/{reportId}/attachments")
    suspend fun uploadAttachments(
        @Header("X-CSRF-Token") csrfToken: String,
        @Path("reportId") reportId: String,
        @Part attachments: List<MultipartBody.Part>
    ): CitizenComplaintDetailResponseDto

    @GET("api/citizen/complaints")
    suspend fun listComplaints(
        @Query("status") status: String? = null
    ): CitizenComplaintListResponseDto

    @GET("api/citizen/complaints/{reportId}")
    suspend fun getComplaintDetail(
        @Path("reportId") reportId: String
    ): CitizenComplaintDetailResponseDto

    @GET("api/citizen/complaints/{reportId}/history")
    suspend fun getHistory(
        @Path("reportId") reportId: String
    ): CitizenComplaintHistoryResponseDto

    @GET("api/citizen/complaints/{reportId}/comments")
    suspend fun getComments(
        @Path("reportId") reportId: String
    ): CitizenComplaintCommentsResponseDto

    @POST("api/citizen/complaints/{reportId}/comments")
    suspend fun addComment(
        @Header("X-CSRF-Token") csrfToken: String,
        @Path("reportId") reportId: String,
        @Body body: CitizenCommentCreateRequestDto
    ): CitizenCommentCreateResponseDto
}
