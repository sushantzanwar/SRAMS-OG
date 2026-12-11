package com.srams.app.citizen.data.api

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface CitizenNotificationApi {
    @GET("api/citizen/notifications")
    suspend fun listNotifications(): CitizenNotificationListResponseDto

    @POST("api/citizen/notifications/{notificationId}/read")
    suspend fun markRead(
        @Header("X-CSRF-Token") csrfToken: String,
        @Path("notificationId") notificationId: String
    ): CitizenNotificationReadResponseDto

    @POST("api/citizen/notifications/read-all")
    suspend fun markAllRead(
        @Header("X-CSRF-Token") csrfToken: String
    ): CitizenNotificationReadAllResponseDto
}
