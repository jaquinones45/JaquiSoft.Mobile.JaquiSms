package com.jaquisoft.jaquisms.core.network.devices

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Device-facing remote SMS job API. Everything travels over HTTPS with the
 * Device access token; the WebSocket only announces that work exists.
 */
interface RemoteSmsApi {

    @GET("device/me/sms/jobs")
    suspend fun listPending(): Response<PendingJobsResponse>

    @POST("device/me/sms/jobs/claim")
    suspend fun claim(): Response<ClaimJobsResponse>

    @GET("device/me/sms/jobs/{jobId}")
    suspend fun getJob(@Path("jobId") jobId: String): Response<JobStatusResponse>

    @POST("device/me/sms/jobs/{jobId}/accept")
    suspend fun accept(
        @Path("jobId") jobId: String,
        @Body body: AcceptJobRequest,
    ): Response<AcceptJobResponse>

    @POST("device/me/sms/jobs/{jobId}/reject")
    suspend fun reject(
        @Path("jobId") jobId: String,
        @Body body: RejectJobRequest,
    ): Response<RejectJobResponse>

    @POST("device/me/sms/jobs/{jobId}/start")
    suspend fun start(
        @Path("jobId") jobId: String,
        @Body body: StartJobRequest,
    ): Response<StartJobResponse>

    @POST("device/me/sms/jobs/{jobId}/results")
    suspend fun submitResult(
        @Path("jobId") jobId: String,
        @Body body: SmsResultRequest,
    ): Response<ResultOutcomeDto>

    @POST("device/me/sms/jobs/results/sync")
    suspend fun syncResults(@Body body: SyncResultsRequest): Response<SyncResultsResponse>
}

@Serializable
data class PendingJobDto(
    val jobId: String,
    val estimatedSegments: Int = 1,
    val expiresAt: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class PendingJobsResponse(
    val pendingCount: Int = 0,
    val jobs: List<PendingJobDto> = emptyList(),
)

@Serializable
data class ClaimedJobDto(
    val jobId: String,
    val attemptId: String,
    val attemptNumber: Int = 1,
    val reservationId: String? = null,
    val reservationExpiresAt: String? = null,
    val executionToken: String,
    val simId: String? = null,
    val phoneNumber: String,
    val message: String,
    val encoding: String = "GSM7",
    val estimatedSegments: Int = 1,
    val expiresAt: String? = null,
)

@Serializable
data class ClaimJobsResponse(val jobs: List<ClaimedJobDto> = emptyList())

@Serializable
data class StartJobResponse(
    val jobId: String,
    val attemptId: String,
    val attemptNumber: Int = 1,
    val reservationId: String? = null,
    val reservationExpiresAt: String? = null,
    val executionToken: String = "",
    val simId: String? = null,
    val phoneNumber: String,
    val message: String,
    val encoding: String = "GSM7",
    val estimatedSegments: Int = 1,
    val expiresAt: String? = null,
    val startedAt: String? = null,
)

@Serializable
data class AcceptJobRequest(
    val attemptId: String,
    val executionToken: String,
    val simId: String? = null,
)

@Serializable
data class AcceptJobResponse(
    val messageId: String,
    val status: String = "ACCEPTED",
    val reservationExpiresAt: String? = null,
)

@Serializable
data class StartJobRequest(
    val attemptId: String,
    val executionToken: String,
)

@Serializable
data class RejectJobRequest(
    val attemptId: String,
    val executionToken: String,
    val reason: String? = null,
)

@Serializable
data class RejectJobResponse(
    val messageId: String,
    val status: String = "WAITING_FOR_DEVICE",
)

@Serializable
data class JobSegmentDto(
    val index: Int = 0,
    val status: String = "PENDING",
    val nativeResultCode: Int? = null,
)

@Serializable
data class JobAttemptDto(
    val attemptId: String,
    val attemptNumber: Int = 1,
    val status: String = "RESERVED",
    val reservedAt: String? = null,
    val reservationExpiresAt: String? = null,
    val startedAt: String? = null,
    val completedAt: String? = null,
)

@Serializable
data class JobStatusResponse(
    @SerialName("messageId") val messageId: String,
    val externalId: String? = null,
    val deviceId: String = "",
    val simId: String? = null,
    val status: String = "UNKNOWN",
    val encoding: String = "GSM7",
    val estimatedSegments: Int = 1,
    val actualSegments: Int? = null,
    val recipient: String? = null,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val acceptedAt: String? = null,
    val sendingAt: String? = null,
    val sentAt: String? = null,
    val deliveredAt: String? = null,
    val failedAt: String? = null,
    val cancelledAt: String? = null,
    val expiredAt: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val attemptCount: Int = 0,
    val segments: List<JobSegmentDto> = emptyList(),
    val attempt: JobAttemptDto? = null,
)

@Serializable
data class ResultSegmentRequest(
    val index: Int,
    val status: String,
    val nativeResultCode: Int? = null,
)

@Serializable
data class SmsResultRequest(
    val eventId: String,
    val messageId: String,
    val attemptId: String,
    val status: String,
    val actualSegments: Int? = null,
    val occurredAt: String? = null,
    val segments: List<ResultSegmentRequest> = emptyList(),
)

@Serializable
data class ResultOutcomeDto(
    val eventId: String,
    val applied: Boolean = false,
    val status: String? = null,
    val reason: String? = null,
)

@Serializable
data class SyncResultsRequest(val results: List<SmsResultRequest> = emptyList())

@Serializable
data class SyncResultsResponse(val results: List<ResultOutcomeDto> = emptyList())
