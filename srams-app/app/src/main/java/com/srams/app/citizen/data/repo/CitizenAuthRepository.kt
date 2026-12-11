package com.srams.app.citizen.data.repo

import com.srams.app.citizen.data.api.CitizenAccountStatusRequestDto
import com.srams.app.citizen.data.api.CitizenAuthApi
import com.srams.app.citizen.data.api.CitizenAuthResponseDto
import com.srams.app.citizen.data.api.CitizenDto
import com.srams.app.citizen.data.api.CitizenErrorResponseDto
import com.srams.app.citizen.data.api.CitizenLoginRequestDto
import com.srams.app.citizen.data.api.CitizenPasswordUpdateRequestDto
import com.srams.app.citizen.data.api.CitizenProfileUpdateRequestDto
import com.srams.app.citizen.data.api.CitizenRegisterRequestDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

sealed interface CitizenAuthResult {
    data class Success(val citizen: CitizenDto) : CitizenAuthResult
    data class Failure(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
        val isUnauthorized: Boolean = false
    ) : CitizenAuthResult
}

sealed interface CitizenMutationResult {
    data class Success(val message: String, val citizen: CitizenDto? = null) : CitizenMutationResult
    data class Failure(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
        val isUnauthorized: Boolean = false
    ) : CitizenMutationResult
}

class CitizenAuthRepository(
    private val api: CitizenAuthApi,
    private val json: Json,
    private val clearCookies: () -> Unit = {}
) {
    @Volatile
    var csrfToken: String? = null
        private set

    @Volatile
    var currentCitizen: CitizenDto? = null
        private set

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    fun consumeSessionExpired() {
        _sessionExpired.value = false
    }

    fun handleUnauthorized() {
        clearLocalSession()
        _sessionExpired.value = true
    }

    fun clearLocalSession() {
        csrfToken = null
        currentCitizen = null
        clearCookies()
    }

    suspend fun register(
        fullName: String,
        email: String,
        mobileNumber: String,
        password: String
    ): CitizenAuthResult = executeAuthCall(
        fallbackMessage = "Unable to create account. Please try again.",
        notifyOn401 = false
    ) {
        api.register(
            CitizenRegisterRequestDto(
                fullName = fullName.trim(),
                email = email.trim(),
                mobileNumber = mobileNumber.trim(),
                password = password
            )
        )
    }

    suspend fun login(email: String, password: String): CitizenAuthResult =
        executeAuthCall(
            fallbackMessage = "Unable to sign in. Please try again.",
            notifyOn401 = false
        ) {
            api.login(
                CitizenLoginRequestDto(
                    email = email.trim(),
                    password = password
                )
            )
        }

    suspend fun restoreSession(): CitizenAuthResult =
        executeAuthCall(
            fallbackMessage = "Unable to verify session.",
            notifyOn401 = false
        ) {
            api.me()
        }

    suspend fun getProfile(): CitizenAuthResult =
        executeAuthCall(
            fallbackMessage = "Unable to load profile. Please try again.",
            notifyOn401 = true
        ) {
            val res = api.getProfile()
            // getProfile returns {"success": true, "citizen": ...} without authenticated/csrf_token
            res.copy(authenticated = res.success)
        }

    suspend fun updateProfile(fullName: String, mobileNumber: String): CitizenMutationResult {
        val token = csrfToken.orEmpty()
        return executeMutationCall("Unable to update profile. Please try again.") {
            api.updateProfile(
                csrfToken = token,
                body = CitizenProfileUpdateRequestDto(
                    fullName = fullName.trim(),
                    mobileNumber = mobileNumber.trim()
                )
            )
        }
    }

    suspend fun updatePassword(currentPassword: String, newPassword: String): CitizenMutationResult {
        val token = csrfToken.orEmpty()
        return executeMutationCall("Unable to update password. Please try again.") {
            api.updatePassword(
                csrfToken = token,
                body = CitizenPasswordUpdateRequestDto(
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )
            )
        }
    }

    suspend fun updateAccountStatus(accountStatus: String): CitizenMutationResult {
        val token = csrfToken.orEmpty()
        val result = executeMutationCall("Unable to update account status. Please try again.") {
            api.updateAccountStatus(
                csrfToken = token,
                body = CitizenAccountStatusRequestDto(accountStatus = accountStatus)
            )
        }
        if (result is CitizenMutationResult.Success &&
            result.citizen?.accountStatus.equals("DISABLED", ignoreCase = true)
        ) {
            clearLocalSession()
        }
        return result
    }

    suspend fun logout(): Boolean {
        val token = csrfToken.orEmpty()
        return try {
            if (token.isNotBlank()) {
                api.logout(token)
            }
            clearLocalSession()
            _sessionExpired.value = false
            true
        } catch (_: Exception) {
            clearLocalSession()
            _sessionExpired.value = false
            false
        }
    }

    private suspend fun executeAuthCall(
        fallbackMessage: String,
        notifyOn401: Boolean,
        block: suspend () -> CitizenAuthResponseDto
    ): CitizenAuthResult {
        return try {
            val response = block()
            val citizen = response.citizen
            if (!response.success || !response.authenticated || citizen == null) {
                return CitizenAuthResult.Failure(response.message ?: fallbackMessage)
            }
            response.csrfToken?.takeIf { it.isNotBlank() }?.let { csrfToken = it }
            currentCitizen = citizen
            _sessionExpired.value = false
            CitizenAuthResult.Success(citizen)
        } catch (e: HttpException) {
            if (e.code() == 401) {
                if (notifyOn401) handleUnauthorized() else clearLocalSession()
            }
            parseHttpError(e, fallbackMessage)
        } catch (_: IOException) {
            CitizenAuthResult.Failure(
                "Cannot reach the server. Make sure the backend is running and try again."
            )
        } catch (_: Exception) {
            CitizenAuthResult.Failure(fallbackMessage)
        }
    }

    private suspend fun executeMutationCall(
        fallbackMessage: String,
        block: suspend () -> CitizenAuthResponseDto
    ): CitizenMutationResult {
        return try {
            val response = block()
            if (!response.success) {
                return CitizenMutationResult.Failure(response.message ?: fallbackMessage)
            }
            response.citizen?.let { currentCitizen = it }
            CitizenMutationResult.Success(
                message = response.message ?: "Saved.",
                citizen = response.citizen
            )
        } catch (e: HttpException) {
            if (e.code() == 401) {
                handleUnauthorized()
            }
            val parsed = parseHttpError(e, fallbackMessage)
            CitizenMutationResult.Failure(
                message = parsed.message,
                fieldErrors = parsed.fieldErrors,
                isUnauthorized = parsed.isUnauthorized
            )
        } catch (_: IOException) {
            CitizenMutationResult.Failure(
                "Cannot reach the server. Make sure the backend is running and try again."
            )
        } catch (_: Exception) {
            CitizenMutationResult.Failure(fallbackMessage)
        }
    }

    private fun parseHttpError(e: HttpException, fallbackMessage: String): CitizenAuthResult.Failure {
        val rawBody = e.response()?.errorBody()?.string()
        if (!rawBody.isNullOrBlank()) {
            val parsed = runCatching {
                json.decodeFromString<CitizenErrorResponseDto>(rawBody)
            }.getOrNull()?.error
            if (parsed != null) {
                val message = parsed.message.takeIf { it.isNotBlank() } ?: fallbackMessage
                return CitizenAuthResult.Failure(
                    message = message,
                    fieldErrors = parsed.fields,
                    isUnauthorized = e.code() == 401
                )
            }
        }
        return CitizenAuthResult.Failure(
            message = fallbackMessage,
            isUnauthorized = e.code() == 401
        )
    }
}
