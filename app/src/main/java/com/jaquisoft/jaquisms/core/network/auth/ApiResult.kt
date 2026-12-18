package com.jaquisoft.jaquisms.core.network.auth

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.IOException

enum class AppErrorCode {
    INVALID_CREDENTIALS,
    EMAIL_NOT_VERIFIED,
    EMAIL_ALREADY_REGISTERED,
    ACCOUNT_SUSPENDED,
    USER_DISABLED,
    SESSION_EXPIRED,
    SESSION_REVOKED,
    INVALID_VERIFICATION_CODE,
    VERIFICATION_CODE_EXPIRED,
    TOO_MANY_ATTEMPTS,
    INVALID_INVITATION,
    INVITATION_EXPIRED,
    INVITATION_EMAIL_MISMATCH,
    PERMISSION_DENIED,
    ACCOUNT_ACCESS_DENIED,
    UNAUTHENTICATED,
    TOKEN_REUSE_DETECTED,
    REFRESH_RETRY,
    RATE_LIMITED,
    VALIDATION_ERROR,
    NOT_FOUND,
    CONFLICT,
    LAST_OWNER_PROTECTION,
    ROLE_NOT_ALLOWED,
    EMAIL_SEND_FAILED,
    DEVICE_ALREADY_REGISTERED,
    DEVICE_NOT_FOUND,
    DEVICE_REVOKED,
    DEVICE_PAUSED,
    DEVICE_ACCOUNT_MISMATCH,
    DEVICE_CREDENTIALS_INVALID,
    DEVICE_SESSION_EXPIRED,
    DEVICE_SIM_NOT_AVAILABLE,
    API_KEY_INVALID,
    API_KEY_EXPIRED,
    API_KEY_REVOKED,
    API_KEY_PAUSED,
    API_KEY_SCOPE_DENIED,
    API_KEY_DEVICE_DENIED,
    API_KEY_SIM_DENIED,
    API_KEY_RATE_LIMIT_EXCEEDED,
    INTEGRATION_VALIDATION_FAILED,
    REMOTE_SMS_NOT_AVAILABLE,
    SMS_JOB_NOT_FOUND,
    SMS_EXECUTION_NOT_AUTHORIZED,
    SMS_RESERVATION_INVALID,
    SMS_RESERVATION_EXPIRED,
    SMS_ALREADY_STARTED,
    SMS_MESSAGE_NOT_FOUND,
    SMS_MESSAGE_NOT_CANCELLABLE,
    SMS_MESSAGE_EXPIRED,
    SMS_LIMIT_EXCEEDED,
    SMS_PENDING_LIMIT_EXCEEDED,
    SMS_CONSENT_REQUIRED,
    SMS_OUTSIDE_ALLOWED_HOURS,
    SMS_RECIPIENT_SUPPRESSED,
    SMS_IDEMPOTENCY_CONFLICT,
    SMS_REMOTE_DISABLED,
    SIM_NOT_AVAILABLE,
    AUTH_ACCOUNT_LINK_REQUIRED,
    AUTH_SOCIAL_ACCOUNT_CONFLICT,
    AUTH_IDENTITY_ALREADY_LINKED,
    AUTH_PROVIDER_NOT_LINKED,
    AUTH_PROVIDER_DISABLED,
    AUTH_PROVIDER_UNKNOWN,
    AUTH_LINKING_DISABLED,
    AUTH_LAST_METHOD_PROTECTION,
    AUTH_PASSWORD_ALREADY_CONFIGURED,
    AUTH_PASSWORD_NOT_CONFIGURED,
    AUTH_REAUTH_REQUIRED,
    AUTH_REGISTRATION_TOKEN_INVALID,
    OAUTH_TRANSACTION_INVALID,
    OAUTH_TRANSACTION_EXPIRED,
    OAUTH_STATE_INVALID,
    OAUTH_NONCE_INVALID,
    OAUTH_TOKEN_INVALID,
    OAUTH_EXCHANGE_INVALID,
    OAUTH_REPLAY_DETECTED,
    OAUTH_EMAIL_REQUIRED,
    OAUTH_CANCELLED,
    SOCIAL_AUTH_UNAVAILABLE,
    SOCIAL_NO_CREDENTIALS,
    SOCIAL_AUTH_FAILED,
    CONNECT_DISABLED,
    CONNECT_PLAN_NOT_ELIGIBLE,
    CONNECT_INVALID_CODE,
    CONNECT_CODE_EXPIRED,
    CONNECT_CODE_ALREADY_USED,
    CONNECT_TOO_MANY_ATTEMPTS,
    CONNECT_REQUEST_NOT_FOUND,
    CONNECT_REQUEST_ALREADY_PROCESSED,
    CONNECT_APPROVAL_EXPIRED,
    CONNECT_DEVICE_NOT_AUTHORIZED,
    CONNECT_DEVICE_REVOKED,
    CONNECT_SIM_UNAVAILABLE,
    CONNECT_PERMISSION_REQUIRED,
    CONNECT_ACCOUNT_MISMATCH,
    CONNECT_SERVICE_UNAVAILABLE,
    CONNECT_SERVICE_AUTH_FAILED,
    CONNECT_PROVISIONING_FAILED,
    CONNECT_CREDENTIAL_EXCHANGE_FAILED,
    CONNECT_WEBHOOK_VERIFICATION_FAILED,
    CONNECT_CONNECTION_ALREADY_EXISTS,
    CONNECT_CONNECTION_REVOKED,
    CONNECT_CONNECTION_NOT_FOUND,
    CONNECT_PENDING_LIMIT_EXCEEDED,
    SERVICE_UNAVAILABLE,
    INTERNAL_ERROR,
    NETWORK_ERROR,
    UNKNOWN_ERROR;

    companion object {
        fun fromApiOrNull(value: String?): AppErrorCode? =
            entries.firstOrNull { it.name == value }

        fun fromApi(value: String?): AppErrorCode =
            fromApiOrNull(value) ?: UNKNOWN_ERROR

        fun fromHttpStatus(status: Int): AppErrorCode = when (status) {
            400 -> VALIDATION_ERROR
            401 -> UNAUTHENTICATED
            403 -> PERMISSION_DENIED
            404 -> NOT_FOUND
            409 -> CONFLICT
            429 -> RATE_LIMITED
            503 -> SERVICE_UNAVAILABLE
            in 500..599 -> INTERNAL_ERROR
            else -> UNKNOWN_ERROR
        }
    }
}

data class AppError(
    val code: AppErrorCode,
    val message: String? = null,
    val httpStatus: Int? = null,
    val retryable: Boolean = code == AppErrorCode.NETWORK_ERROR ||
        code == AppErrorCode.SERVICE_UNAVAILABLE ||
        code == AppErrorCode.CONNECT_SERVICE_UNAVAILABLE ||
        code == AppErrorCode.INTERNAL_ERROR,
)

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: AppError) : ApiResult<Nothing>
}

val ApiResult<*>.isSuccessful: Boolean get() = this is ApiResult.Success

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.value

fun Throwable.toNetworkFailure(): AppError = when (this) {
    is IOException -> AppError(AppErrorCode.NETWORK_ERROR, message)
    else -> AppError(AppErrorCode.UNKNOWN_ERROR, message)
}

suspend fun <T> apiCall(
    json: Json,
    request: suspend () -> Response<T>,
): ApiResult<T> {
    val response = try {
        request()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        return ApiResult.Failure(error.toNetworkFailure())
    }

    if (response.isSuccessful) {
        val body = response.body()
        return if (body != null) {
            ApiResult.Success(body)
        } else {
            ApiResult.Failure(AppError(AppErrorCode.UNKNOWN_ERROR, "Empty response body"))
        }
    }

    return ApiResult.Failure(parseError(json, response))
}

fun parseError(json: Json, response: Response<*>): AppError =
    parseErrorBody(
        json = json,
        raw = runCatching { response.errorBody()?.string() }.getOrNull(),
        status = response.code(),
    )

fun parseError(json: Json, response: okhttp3.Response): AppError =
    parseErrorBody(
        json = json,
        raw = runCatching { response.body?.string() }.getOrNull(),
        status = response.code,
    )

private fun parseErrorBody(json: Json, raw: String?, status: Int): AppError {
    val dto = raw?.takeIf { it.isNotBlank() }?.let {
        runCatching { json.decodeFromString(ApiErrorDto.serializer(), it) }.getOrNull()
    }
    val code = dto?.code?.let(AppErrorCode::fromApiOrNull)
        ?: AppErrorCode.fromHttpStatus(status)
    return AppError(code, dto?.message, status)
}