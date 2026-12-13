package com.jaquisoft.jaquisms.navigation

import android.net.Uri

object Routes {
    const val HOME = "home"
    const val CONNECTION = "connection"
    const val ADVANCED_SETTINGS = "advanced_settings"
    const val HISTORY = "history"
    const val INTEGRATIONS = "integrations"
    const val SETTINGS = "settings"
    const val SEND_SMS = "send_sms"
    const val DIAGNOSTICS = "diagnostics"
    const val MESSAGE_DETAIL = "message/{messageId}"
    const val PROFILE = "profile"
    const val ACCOUNT_SETTINGS = "account_settings"
    const val MEMBERS = "members"
    const val INVITATIONS = "invitations"
    const val SECURITY = "security"
    const val ACCESS_METHODS = "access_methods"
    const val PASSWORD_SETUP = "password_setup"
    const val AUDIT = "audit"
    const val DEVICES = "devices"
    const val DEVICE_REGISTRATION = "device_registration"
    const val DEVICE_DETAIL = "device_detail/{deviceId}"
    const val API_KEY_WIZARD = "api_key_wizard?deviceId={deviceId}"
    const val API_KEY_CREATED = "api_key_created"
    const val API_KEY_DETAIL = "api_key_detail/{apiKeyId}"
    const val INTEGRATION_GUIDE = "integration_guide"
    const val WEBHOOKS = "webhooks"
    const val WEBHOOK_WIZARD = "webhook_wizard"
    const val WEBHOOK_SECRET = "webhook_secret"
    const val WEBHOOK_DETAIL = "webhook_detail/{webhookId}"
    const val DEVELOPER_DOCS = "developer_docs"
    const val API_EXAMPLES = "api_examples"
    const val DEVELOPER_TOOLS = "developer_tools"
    const val API_LOGS = "api_logs"
    const val PLAYGROUND = "playground"
    const val SANDBOX_INFO = "sandbox_info"
    const val GATEWAY_STATUS = "gateway_status"
    const val REMOTE_SMS = "remote_sms"
    const val REMOTE_SMS_DETAIL = "remote_sms_detail/{jobId}"
    const val USAGE = "usage"
    const val PENDING = "pending_messages"
    const val CONSENT = "consent"

    val bottomBarRoutes = setOf(HOME, CONNECTION, SETTINGS)

    fun messageDetail(messageId: String): String = "message/${Uri.encode(messageId)}"

    fun deviceDetail(deviceId: String): String = "device_detail/${Uri.encode(deviceId)}"

    fun apiKeyDetail(apiKeyId: String): String = "api_key_detail/${Uri.encode(apiKeyId)}"

    fun apiKeyWizard(deviceId: String?): String =
        if (deviceId.isNullOrBlank()) "api_key_wizard" else "api_key_wizard?deviceId=${Uri.encode(deviceId)}"

    fun remoteSmsDetail(jobId: String): String = "remote_sms_detail/${Uri.encode(jobId)}"

    fun webhookDetail(webhookId: String): String = "webhook_detail/${Uri.encode(webhookId)}"
}