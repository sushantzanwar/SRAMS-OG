package com.srams.app.citizen.data.repo

import com.srams.app.citizen.data.api.CitizenCommentCreateRequestDto
import com.srams.app.citizen.data.api.CitizenComplaintApi
import com.srams.app.citizen.data.api.CitizenComplaintCommentDto
import com.srams.app.citizen.data.api.CitizenComplaintCreateRequestDto
import com.srams.app.citizen.data.api.CitizenComplaintDto
import com.srams.app.citizen.data.api.CitizenComplaintHistoryDto
import com.srams.app.citizen.data.api.CitizenErrorResponseDto
import com.srams.app.citizen.data.local.ReportDraft
import com.srams.app.citizen.data.mock.ProblemType
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface CitizenComplaintResult<out T> {
    data class Success<T>(val data: T) : CitizenComplaintResult<T>
    data class Failure(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
        val isUnauthorized: Boolean = false
    ) : CitizenComplaintResult<Nothing>
}

class CitizenComplaintRepository(
    private val api: CitizenComplaintApi,
    private val authRepository: CitizenAuthRepository,
    private val json: Json
) {
    suspend fun listComplaints(status: String? = null): CitizenComplaintResult<List<CitizenComplaintDto>> =
        safeCall("Unable to load your complaints. Please try again.") {
            api.listComplaints(status = status).complaints
        }

    suspend fun getComplaintDetail(reportId: String): CitizenComplaintResult<CitizenComplaintDto> =
        safeCall("Unable to load complaint details. Please try again.") {
            api.getComplaintDetail(reportId).complaint
                ?: throw IllegalStateException("Complaint not found.")
        }

    suspend fun getHistory(reportId: String): CitizenComplaintResult<List<CitizenComplaintHistoryDto>> =
        safeCall("Unable to load status history.") {
            api.getHistory(reportId).history
        }

    suspend fun getComments(reportId: String): CitizenComplaintResult<List<CitizenComplaintCommentDto>> =
        safeCall("Unable to load comments.") {
            api.getComments(reportId).comments
        }

    suspend fun addComment(reportId: String, message: String): CitizenComplaintResult<CitizenComplaintCommentDto> {
        val token = authRepository.csrfToken.orEmpty()
        return safeCall("Unable to post comment. Please try again.") {
            api.addComment(
                csrfToken = token,
                reportId = reportId,
                body = CitizenCommentCreateRequestDto(message = message.trim())
            ).comment ?: throw IllegalStateException("Comment missing in response.")
        }
    }

    suspend fun submitReport(draft: ReportDraft): CitizenComplaintResult<CitizenComplaintDto> {
        val lat = draft.latitude
        val lon = draft.longitude
        if (lat == null || lon == null) {
            return CitizenComplaintResult.Failure("Capture or confirm a GPS location before submitting.")
        }

        val token = authRepository.csrfToken.orEmpty()
        val problemLabel = draft.problemType?.label ?: "Road issue"
        val deptSuffix = draft.departmentName?.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
        val title = "$problemLabel$deptSuffix".take(200)
        val rawDesc = buildString {
            append(draft.description.trim())
            if (draft.problemDuration != null) {
                if (isNotEmpty()) append("\n")
                append("Duration: ${draft.problemDuration.label}")
            }
            if (!draft.departmentName.isNullOrBlank()) {
                if (isNotEmpty()) append("\n")
                append("Department: ${draft.departmentName}")
            }
        }
        val description = if (rawDesc.length >= 10) rawDesc else "$problemLabel reported via SRAMS app."

        val createdResult = safeCall("Unable to submit your report. Please try again.") {
            api.submitComplaint(
                csrfToken = token,
                body = CitizenComplaintCreateRequestDto(
                    title = title,
                    description = description.take(2000),
                    category = mapCategory(draft.problemType),
                    latitude = lat,
                    longitude = lon,
                    locationAccuracyM = draft.locationAccuracyM
                )
            ).complaint ?: throw IllegalStateException("Created complaint missing in response.")
        }

        if (createdResult !is CitizenComplaintResult.Success) {
            return createdResult
        }

        val created = createdResult.data
        val photoFiles = draft.photoPaths.map(::File).filter { it.isFile && it.length() > 0L }
        if (photoFiles.isEmpty()) {
            return CitizenComplaintResult.Success(created)
        }

        val parts = photoFiles.map { file ->
            val mime = when (file.extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            MultipartBody.Part.createFormData(
                "attachments",
                file.name,
                file.asRequestBody(mime.toMediaTypeOrNull())
            )
        }

        val uploadResult = safeCall("Report created, but photo upload failed. Please try again.") {
            api.uploadAttachments(
                csrfToken = token,
                reportId = created.reportId,
                attachments = parts
            ).complaint ?: created
        }
        return when (uploadResult) {
            is CitizenComplaintResult.Success -> uploadResult
            is CitizenComplaintResult.Failure -> uploadResult
        }
    }

    private fun mapCategory(type: ProblemType?): String = when (type) {
        ProblemType.POTHOLE -> "pothole"
        ProblemType.ROAD_CRACK -> "crack"
        ProblemType.UNEVEN_SURFACE -> "surface_damage"
        ProblemType.WATERLOGGING -> "waterlogging"
        ProblemType.SUBSIDENCE -> "shoulder_erosion"
        ProblemType.OTHER, ProblemType.NOT_SURE, null -> "other"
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
        } catch (_: SocketTimeoutException) {
            CitizenComplaintResult.Failure(
                "The server took too long to respond. Please check My Complaints or try again."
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
