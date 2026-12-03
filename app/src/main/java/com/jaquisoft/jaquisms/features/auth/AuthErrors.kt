package com.jaquisoft.jaquisms.features.auth

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode

@StringRes
fun AppErrorCode.messageRes(): Int = when (this) {
    AppErrorCode.INVALID_CREDENTIALS -> R.string.error_invalid_credentials
    AppErrorCode.EMAIL_NOT_VERIFIED -> R.string.error_email_not_verified
    AppErrorCode.EMAIL_ALREADY_REGISTERED -> R.string.error_email_already_registered
    AppErrorCode.ACCOUNT_SUSPENDED -> R.string.error_account_suspended
    AppErrorCode.USER_DISABLED -> R.string.error_user_disabled
    AppErrorCode.SESSION_EXPIRED -> R.string.error_session_expired
    AppErrorCode.SESSION_REVOKED -> R.string.error_session_revoked
    AppErrorCode.INVALID_VERIFICATION_CODE -> R.string.error_invalid_code
    AppErrorCode.VERIFICATION_CODE_EXPIRED -> R.string.error_code_expired
    AppErrorCode.TOO_MANY_ATTEMPTS -> R.string.error_too_many_attempts
    AppErrorCode.INVALID_INVITATION -> R.string.error_invalid_invitation
    AppErrorCode.INVITATION_EXPIRED -> R.string.error_invitation_expired
    AppErrorCode.INVITATION_EMAIL_MISMATCH -> R.string.error_invitation_mismatch
    AppErrorCode.PERMISSION_DENIED -> R.string.error_permission_denied
    AppErrorCode.ACCOUNT_ACCESS_DENIED -> R.string.error_account_access_denied
    AppErrorCode.UNAUTHENTICATED -> R.string.error_unauthenticated
    AppErrorCode.TOKEN_REUSE_DETECTED -> R.string.error_token_reuse
    AppErrorCode.REFRESH_RETRY -> R.string.error_refresh_retry
    AppErrorCode.RATE_LIMITED -> R.string.error_rate_limited
    AppErrorCode.VALIDATION_ERROR -> R.string.error_validation
    AppErrorCode.NOT_FOUND -> R.string.error_not_found
    AppErrorCode.CONFLICT -> R.string.error_conflict
    AppErrorCode.LAST_OWNER_PROTECTION -> R.string.error_last_owner
    AppErrorCode.ROLE_NOT_ALLOWED -> R.string.error_role_not_allowed
    AppErrorCode.EMAIL_SEND_FAILED -> R.string.error_email_send_failed
    AppErrorCode.DEVICE_ALREADY_REGISTERED -> R.string.error_device_already_registered
    AppErrorCode.DEVICE_NOT_FOUND -> R.string.error_device_not_found
    AppErrorCode.DEVICE_REVOKED -> R.string.error_device_revoked
    AppErrorCode.DEVICE_PAUSED -> R.string.error_device_paused
    AppErrorCode.DEVICE_ACCOUNT_MISMATCH -> R.string.error_device_account_mismatch
    AppErrorCode.DEVICE_CREDENTIALS_INVALID -> R.string.error_device_credentials_invalid
    AppErrorCode.DEVICE_SESSION_EXPIRED -> R.string.error_device_session_expired
    AppErrorCode.DEVICE_SIM_NOT_AVAILABLE -> R.string.error_device_sim_not_available
    AppErrorCode.API_KEY_INVALID -> R.string.error_api_key_invalid
    AppErrorCode.API_KEY_EXPIRED -> R.string.error_api_key_expired
    AppErrorCode.API_KEY_REVOKED -> R.string.error_api_key_revoked
    AppErrorCode.API_KEY_PAUSED -> R.string.error_api_key_paused
    AppErrorCode.API_KEY_SCOPE_DENIED -> R.string.error_api_key_scope_denied
    AppErrorCode.API_KEY_DEVICE_DENIED -> R.string.error_api_key_device_denied
    AppErrorCode.API_KEY_SIM_DENIED -> R.string.error_api_key_sim_denied
    AppErrorCode.API_KEY_RATE_LIMIT_EXCEEDED -> R.string.error_api_key_rate_limited
    AppErrorCode.INTEGRATION_VALIDATION_FAILED -> R.string.error_integration_validation_failed
    AppErrorCode.REMOTE_SMS_NOT_AVAILABLE,
    AppErrorCode.SMS_REMOTE_DISABLED,
    -> R.string.error_remote_sms_not_available
    AppErrorCode.SMS_JOB_NOT_FOUND -> R.string.error_sms_job_not_found
    AppErrorCode.SMS_EXECUTION_NOT_AUTHORIZED -> R.string.error_sms_execution_not_authorized
    AppErrorCode.SMS_RESERVATION_INVALID -> R.string.error_sms_reservation_invalid
    AppErrorCode.SMS_RESERVATION_EXPIRED -> R.string.error_sms_reservation_expired
    AppErrorCode.SMS_ALREADY_STARTED -> R.string.error_sms_already_started
    AppErrorCode.SMS_MESSAGE_NOT_CANCELLABLE -> R.string.error_sms_message_not_cancellable
    AppErrorCode.SMS_MESSAGE_EXPIRED -> R.string.error_sms_message_expired
    AppErrorCode.SMS_RECIPIENT_SUPPRESSED -> R.string.error_sms_recipient_suppressed
    AppErrorCode.SMS_IDEMPOTENCY_CONFLICT -> R.string.error_sms_idempotency_conflict
    AppErrorCode.SMS_MESSAGE_NOT_FOUND -> R.string.error_not_found
    AppErrorCode.SMS_LIMIT_EXCEEDED -> R.string.sms_error_limit_reached
    AppErrorCode.SMS_PENDING_LIMIT_EXCEEDED -> R.string.error_sms_pending_limit
    AppErrorCode.SMS_CONSENT_REQUIRED -> R.string.error_sms_consent_required
    AppErrorCode.SMS_OUTSIDE_ALLOWED_HOURS -> R.string.error_sms_outside_hours
    AppErrorCode.SIM_NOT_AVAILABLE -> R.string.error_sim_not_available
    AppErrorCode.AUTH_ACCOUNT_LINK_REQUIRED -> R.string.error_auth_link_required
    AppErrorCode.AUTH_SOCIAL_ACCOUNT_CONFLICT -> R.string.error_social_conflict
    AppErrorCode.AUTH_IDENTITY_ALREADY_LINKED -> R.string.error_identity_already_linked
    AppErrorCode.AUTH_PROVIDER_NOT_LINKED -> R.string.error_provider_not_linked
    AppErrorCode.AUTH_PROVIDER_DISABLED,
    AppErrorCode.AUTH_PROVIDER_UNKNOWN,
    -> R.string.error_provider_disabled
    AppErrorCode.AUTH_LINKING_DISABLED -> R.string.error_linking_disabled
    AppErrorCode.AUTH_LAST_METHOD_PROTECTION -> R.string.error_last_method
    AppErrorCode.AUTH_PASSWORD_ALREADY_CONFIGURED -> R.string.error_password_already_configured
    AppErrorCode.AUTH_PASSWORD_NOT_CONFIGURED -> R.string.error_password_not_configured
    AppErrorCode.AUTH_REAUTH_REQUIRED -> R.string.error_reauth_required
    AppErrorCode.AUTH_REGISTRATION_TOKEN_INVALID -> R.string.error_registration_expired
    AppErrorCode.OAUTH_TRANSACTION_INVALID,
    AppErrorCode.OAUTH_TRANSACTION_EXPIRED,
    AppErrorCode.OAUTH_STATE_INVALID,
    AppErrorCode.OAUTH_EXCHANGE_INVALID,
    -> R.string.error_oauth_expired
    AppErrorCode.OAUTH_NONCE_INVALID,
    AppErrorCode.OAUTH_TOKEN_INVALID,
    -> R.string.error_oauth_failed
    AppErrorCode.OAUTH_REPLAY_DETECTED -> R.string.error_oauth_replay
    AppErrorCode.OAUTH_EMAIL_REQUIRED -> R.string.error_oauth_email_required
    AppErrorCode.OAUTH_CANCELLED -> R.string.error_oauth_cancelled
    AppErrorCode.SOCIAL_AUTH_UNAVAILABLE -> R.string.error_social_unavailable
    AppErrorCode.SOCIAL_NO_CREDENTIALS -> R.string.error_social_no_accounts
    AppErrorCode.SOCIAL_AUTH_FAILED -> R.string.error_social_failed
    AppErrorCode.SERVICE_UNAVAILABLE -> R.string.error_service_unavailable
    AppErrorCode.INTERNAL_ERROR -> R.string.error_internal
    AppErrorCode.NETWORK_ERROR -> R.string.error_network_unavailable
    AppErrorCode.UNKNOWN_ERROR -> R.string.error_unknown
}

@Composable
fun AppErrorCode.message(): String = stringResource(messageRes())

@StringRes
fun AccountRole.labelRes(): Int = when (this) {
    AccountRole.OWNER -> R.string.role_owner
    AccountRole.ADMIN -> R.string.role_admin
    AccountRole.OPERATOR -> R.string.role_operator
    AccountRole.VIEWER -> R.string.role_viewer
}

@Composable
fun AccountRole.label(): String = stringResource(labelRes())