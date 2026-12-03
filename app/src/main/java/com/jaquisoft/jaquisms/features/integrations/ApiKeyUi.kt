package com.jaquisoft.jaquisms.features.integrations

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus

@Composable
fun ApiKeyStatus.label(): String = when (this) {
    ApiKeyStatus.ACTIVE -> stringResource(R.string.apikey_status_active)
    ApiKeyStatus.PAUSED -> stringResource(R.string.apikey_status_paused)
    ApiKeyStatus.REVOKED -> stringResource(R.string.apikey_status_revoked)
    ApiKeyStatus.EXPIRED -> stringResource(R.string.apikey_status_expired)
}

fun ApiKeyStatus.tone(): StatusTone = when (this) {
    ApiKeyStatus.ACTIVE -> StatusTone.SUCCESS
    ApiKeyStatus.PAUSED, ApiKeyStatus.EXPIRED -> StatusTone.WARNING
    ApiKeyStatus.REVOKED -> StatusTone.ERROR
}

fun ApiKeyEnvironment.labelValue(): String = name

@Composable
fun ApiKeyEnvironment.label(): String = when (this) {
    ApiKeyEnvironment.LIVE -> stringResource(R.string.apikey_env_live)
    ApiKeyEnvironment.TEST -> stringResource(R.string.apikey_env_test)
}

fun ApiKeyEnvironment.tone(): StatusTone = when (this) {
    ApiKeyEnvironment.LIVE -> StatusTone.SUCCESS
    ApiKeyEnvironment.TEST -> StatusTone.NEUTRAL
}

@Composable
fun scopeLabel(scope: String): String = when (scope) {
    ApiKeyScopes.INTEGRATION_VALIDATE -> stringResource(R.string.apikey_scope_integration_validate)
    ApiKeyScopes.DEVICES_READ -> stringResource(R.string.apikey_scope_devices_read)
    ApiKeyScopes.DEVICES_STATUS -> stringResource(R.string.apikey_scope_devices_status)
    ApiKeyScopes.SMS_SEND -> stringResource(R.string.apikey_scope_sms_send)
    ApiKeyScopes.SMS_READ -> stringResource(R.string.apikey_scope_sms_read)
    ApiKeyScopes.SMS_CANCEL -> stringResource(R.string.apikey_scope_sms_cancel)
    ApiKeyScopes.USAGE_READ -> stringResource(R.string.apikey_scope_usage_read)
    else -> ApiKeyScopes.label(scope)
}
