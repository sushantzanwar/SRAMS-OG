package com.srams.app.citizen.data.repo

import com.srams.app.citizen.data.api.CitizenErrorResponseDto
import com.srams.app.citizen.data.api.CitizenNotificationApi
import com.srams.app.citizen.data.api.CitizenNotificationDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

data class CitizenNotificationsBundle(
    val notifications: List<CitizenNotificationDto>,
    val unreadCount: Int
)

class CitizenNotificationRepository(
    private val api: CitizenNotificationApi,
    private val authRepository: CitizenAuthRepository,
    private val json: Json
) {
    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    suspend fun listNotifications(): CitizenComplaintResult<CitizenNotificationsBundle> =
        safeCall("Unable to load notifications. Please try again.") {
            val res = api.listNotifications()
            _unreadCount.value = res.unreadCount
            CitizenNotificationsBundle(
                notifications = res.notifications,
                unreadCount = res.unreadCount
            )
        }

    suspend fun markRead(notificationId: String): CitizenComplaintResult<Unit> =
        safeCall("Unable to mark notification as read.") {
            api.markRead(
                csrfToken = authRepository.csrfToken.orEmpty(),
                notificationId = notificationId
            )
            _unreadCount.value = (_unreadCount.value - 1).coerceAtLeast(0)
        }

    suspend fun markAllRead(): CitizenComplaintResult<Int> =
        safeCall("Unable to mark all notifications as read.") {
            val res = api.markAllRead(csrfToken = authRepository.csrfToken.orEmpty())
            _unreadCount.value = 0
            res.updatedCount
        }

    private suspend fun <T> safeCall(
        fallbackMessage: String,
        block: suspend () -> T
    ): CitizenComplaintResult<T> {
        return try {
            CitizenComplaintResult.Success(block())
        } catch (e: HttpException) {
            if (e.code() == 401) {
                authRepository.handleUnauthorized()
            }
            val rawBody = e.response()?.errorBody()?.string()
            if (!rawBody.isNullOrBlank()) {
                val parsed = runCatching {
                    json.decodeFromString<CitizenErrorResponseDto>(rawBody)
                }.getOrNull()?.error
                if (parsed != null) {
                    return CitizenComplaintResult.Failure(
                        message = parsed.message.takeIf { it.isNotBlank() } ?: fallbackMessage,
                        fieldErrors = parsed.fields,
                        isUnauthorized = e.code() == 401
                    )
                }
            }
            CitizenComplaintResult.Failure(
                message = fallbackMessage,
                isUnauthorized = e.code() == 401
            )
        } catch (_: IOException) {
            CitizenComplaintResult.Failure(
                "Cannot reach the server. Make sure the backend is running and try again."
            )
        } catch (_: Exception) {
            CitizenComplaintResult.Failure(fallbackMessage)
        }
    }
}
