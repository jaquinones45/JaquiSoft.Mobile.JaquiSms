package com.jaquisoft.jaquisms.core.auth

import kotlinx.serialization.Serializable

@Serializable
enum class AccountRole {
    OWNER,
    ADMIN,
    OPERATOR,
    VIEWER;

    fun permissions(): Set<String> = when (this) {
        OWNER -> setOf(
            "account:view", "account:update", "members:manage", "owners:manage",
            "devices:view", "devices:manage", "api_keys:manage", "sms:send",
            "history:view", "usage:view", "webhooks:manage", "audit:view",
            "connect:manage",
        )

        ADMIN -> setOf(
            "account:view", "account:update", "members:manage",
            "devices:view", "devices:manage", "api_keys:manage", "sms:send",
            "history:view", "usage:view", "webhooks:manage", "audit:view",
            "connect:manage",
        )

        OPERATOR -> setOf(
            "account:view", "devices:view", "sms:send", "history:view", "usage:view",
            "connect:manage",
        )

        VIEWER -> setOf("account:view", "devices:view", "history:view", "usage:view")
    }

    fun has(permission: String): Boolean = permission in permissions()

    companion object {
        fun fromStorage(value: String?): AccountRole =
            entries.firstOrNull { it.name == value } ?: VIEWER
    }
}

@Serializable
data class AuthUser(
    val id: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val emailVerified: Boolean = true,
    val avatarUrl: String? = null,
    val hasPassword: Boolean = true,
    val lastAuthProvider: String? = null,
    val locale: String = "es-CO",
    val timezone: String = "America/Bogota",
) {
    val displayName: String get() = "$firstName $lastName".trim()
}

enum class SocialProvider(val apiValue: String) {
    GOOGLE("google"),
    GITHUB("github");

    companion object {
        fun fromApi(value: String?): SocialProvider? =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}

/** Pending account creation after a social sign-in found no existing user. */
data class SocialRegistrationDraft(
    val registrationToken: String,
    val provider: SocialProvider,
    val email: String?,
    val emailVerified: Boolean,
    val emailRequired: Boolean,
    val suggestedFirstName: String? = null,
    val suggestedLastName: String? = null,
    val suggestedAvatarUrl: String? = null,
)

@Serializable
data class AccountSummary(
    val id: String,
    val name: String,
    val role: AccountRole,
    val status: String = "ACTIVE",
)

@Serializable
data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val sessionId: String,
)

@Serializable
data class CachedSession(
    val user: AuthUser,
    val accounts: List<AccountSummary>,
    val activeAccountId: String?,
)

@Serializable
data class SessionInfo(
    val id: String,
    val deviceName: String? = null,
    val platform: String? = null,
    val appVersion: String? = null,
    val createdAt: String,
    val lastActivityAt: String,
    val current: Boolean,
    val status: String,
)

@Serializable
data class MemberInfo(
    val id: String,
    val userId: String,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val role: AccountRole,
    val status: String = "ACTIVE",
    val joinedAt: String? = null,
) {
    val displayName: String get() = "$firstName $lastName".trim().ifBlank { email }
}

@Serializable
data class InvitationInfo(
    val id: String,
    val email: String,
    val role: AccountRole,
    val status: String,
    val expiresAt: String,
    val createdAt: String,
    val acceptedAt: String? = null,
)

@Serializable
data class AccountSettings(
    val defaultCountry: String = "CO",
    val timezone: String = "America/Bogota",
    val locale: String = "es-CO",
)

@Serializable
data class AccountDetails(
    val id: String,
    val name: String,
    val status: String = "ACTIVE",
    val role: AccountRole = AccountRole.VIEWER,
    val settings: AccountSettings = AccountSettings(),
)

@Serializable
data class PermissionsInfo(
    val accountId: String,
    val role: AccountRole,
    val permissions: List<String> = emptyList(),
)

@Serializable
data class AuditEntry(
    val id: String,
    val action: String,
    val resourceType: String? = null,
    val resourceId: String? = null,
    val actorUserId: String? = null,
    val requestId: String? = null,
    val metadata: Map<String, String>? = null,
    val createdAt: String,
)

sealed interface AuthState {
    data object Initializing : AuthState
    data object Unauthenticated : AuthState
    data class EmailVerificationRequired(val email: String) : AuthState
    data class Authenticated(
        val user: AuthUser,
        val accounts: List<AccountSummary>,
        val activeAccount: AccountSummary,
    ) : AuthState

    data class AccountSelectionRequired(
        val user: AuthUser,
        val accounts: List<AccountSummary>,
    ) : AuthState

    data class SocialRegistrationRequired(val draft: SocialRegistrationDraft) : AuthState

    data object SessionExpired : AuthState
}

fun AuthState.userOrNull(): AuthUser? = when (this) {
    is AuthState.Authenticated -> user
    is AuthState.AccountSelectionRequired -> user
    else -> null
}

fun AuthState.activeAccountOrNull(): AccountSummary? =
    (this as? AuthState.Authenticated)?.activeAccount