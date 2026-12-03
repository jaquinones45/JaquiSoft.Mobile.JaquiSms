package com.jaquisoft.jaquisms.core.network.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ApiErrorDto(
    val statusCode: Int? = null,
    val error: String? = null,
    val code: String? = null,
    val message: String? = null,
    val requestId: String? = null,
    val timestamp: String? = null,
    val path: String? = null,
)

@Serializable
data class RegisterRequest(
    val firstName: String,
    val lastName: String,
    val email: String,
    val password: String,
    val acceptTerms: Boolean = true,
    val acceptPrivacyPolicy: Boolean = true,
    val locale: String? = null,
    val timezone: String? = null,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    val installationId: String? = null,
    val deviceName: String? = null,
    val appVersion: String? = null,
)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class VerifyEmailRequest(val email: String, val code: String)

@Serializable
data class ResendVerificationRequest(val email: String)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(val email: String, val code: String, val newPassword: String)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class ChangeEmailRequest(val newEmail: String, val currentPassword: String)

@Serializable
data class VerifyEmailChangeRequest(val code: String)

@Serializable
data class UpdateProfileRequest(
    val firstName: String? = null,
    val lastName: String? = null,
    val locale: String? = null,
    val timezone: String? = null,
)

@Serializable
data class UserDto(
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
)

@Serializable
data class AccountSummaryDto(
    val id: String,
    val name: String,
    val role: String,
    val status: String = "ACTIVE",
)

@Serializable
data class TokenPairDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val sessionId: String,
)

@Serializable
data class LoginResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val sessionId: String,
    val user: UserDto,
    val accounts: List<AccountSummaryDto> = emptyList(),
)

@Serializable
data class RegisterResponse(
    val user: UserDto,
    val account: AccountSummaryDto,
    val verificationRequired: Boolean = true,
)

@Serializable
data class VerifiedResponse(val verified: Boolean)

@Serializable
data class RequestedResponse(val requested: Boolean)

@Serializable
data class ResetResponse(val reset: Boolean)

@Serializable
data class LoggedOutResponse(val loggedOut: Boolean = true)

@Serializable
data class RevokedCountResponse(val revoked: Int = 0)

@Serializable
data class RevokedResponse(val revoked: Boolean = true)

@Serializable
data class ChangedResponse(val changed: Boolean = true)

@Serializable
data class UserEnvelope(val user: UserDto)

@Serializable
data class MeResponse(val user: UserDto, val accounts: List<AccountSummaryDto> = emptyList())

@Serializable
data class AccountsEnvelope(val accounts: List<AccountSummaryDto> = emptyList())

@Serializable
data class AccountSettingsDto(
    val defaultCountry: String = "CO",
    val timezone: String = "America/Bogota",
    val locale: String = "es-CO",
)

@Serializable
data class AccountDetailsDto(
    val id: String,
    val name: String,
    val status: String = "ACTIVE",
    val role: String = "VIEWER",
    val settings: AccountSettingsDto? = null,
)

@Serializable
data class AccountEnvelope(val account: AccountDetailsDto)

@Serializable
data class AccountSettingsRequest(
    val defaultCountry: String? = null,
    val timezone: String? = null,
    val locale: String? = null,
)

@Serializable
data class CreateAccountRequest(
    val name: String,
    val settings: AccountSettingsRequest? = null,
)

@Serializable
data class UpdateAccountRequest(
    val name: String? = null,
    val settings: AccountSettingsRequest? = null,
)

@Serializable
data class PermissionsResponse(
    val accountId: String,
    val role: String,
    val permissions: List<String> = emptyList(),
)

@Serializable
data class SessionDto(
    val id: String,
    val deviceName: String? = null,
    val platform: String? = null,
    val appVersion: String? = null,
    val createdAt: String,
    val lastActivityAt: String,
    val current: Boolean = false,
    val status: String = "ACTIVE",
)

@Serializable
data class MemberDto(
    val id: String,
    val userId: String,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val role: String,
    val status: String = "ACTIVE",
    val joinedAt: String? = null,
)

@Serializable
data class MembersResponse(val items: List<MemberDto> = emptyList())

@Serializable
data class MemberEnvelope(val member: MemberDto)

@Serializable
data class RemovedResponse(val removed: Boolean = true)

@Serializable
data class UpdateMemberRoleRequest(val role: String)

@Serializable
data class InvitationDto(
    val id: String,
    val email: String,
    val role: String,
    val status: String,
    val expiresAt: String,
    val createdAt: String,
    val acceptedAt: String? = null,
)

@Serializable
data class InvitationEnvelope(val invitation: InvitationDto)

@Serializable
data class InvitationsResponse(val items: List<InvitationDto> = emptyList())

@Serializable
data class CreateInvitationRequest(val email: String, val role: String)

@Serializable
data class AcceptInvitationRequest(val code: String)

@Serializable
data class AcceptedAccountDto(
    val accountId: String,
    val name: String,
    val role: String,
)

@Serializable
data class AcceptInvitationResponse(val account: AcceptedAccountDto)

@Serializable
data class AuditEntryDto(
    @SerialName("_id") val id: String? = null,
    val accountId: String? = null,
    val actorUserId: String? = null,
    val action: String,
    val resourceType: String? = null,
    val resourceId: String? = null,
    val requestId: String? = null,
    val metadata: JsonObject? = null,
    val createdAt: String,
    val updatedAt: String? = null,
)

@Serializable
data class AuditResponse(
    val items: List<AuditEntryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 20,
)
// ---------------------------------------------------------------------------
// Phase 09.1 — social authentication (Google / GitHub)
// ---------------------------------------------------------------------------

@Serializable
data class ProviderStatusDto(val id: String, val enabled: Boolean = false)

@Serializable
data class ProvidersResponse(val providers: List<ProviderStatusDto> = emptyList())

@Serializable
data class OAuthMetaRequest(
    val installationId: String? = null,
    val deviceName: String? = null,
    val appVersion: String? = null,
)

@Serializable
data class GoogleChallengeRequest(
    val intent: String = "SIGN_IN",
    val installationId: String? = null,
    val deviceName: String? = null,
    val appVersion: String? = null,
)

@Serializable
data class GoogleChallengeResponse(
    val provider: String = "google",
    val challengeId: String,
    val nonce: String,
    val serverClientId: String = "",
    val expiresIn: Int = 600,
)

@Serializable
data class GoogleLoginRequest(
    val challengeId: String,
    val nonce: String,
    val idToken: String,
    val intent: String = "SIGN_IN",
    val installationId: String? = null,
    val deviceName: String? = null,
    val appVersion: String? = null,
)

@Serializable
data class GithubStartRequest(
    val intent: String = "SIGN_IN",
    val returnChallenge: String,
    val installationId: String? = null,
    val deviceName: String? = null,
    val appVersion: String? = null,
)

@Serializable
data class GithubStartResponse(
    val provider: String = "github",
    val transactionId: String,
    val authorizationUrl: String,
    val expiresIn: Int = 600,
)

@Serializable
data class OAuthExchangeRequest(
    val code: String,
    val transactionId: String,
    val verifier: String,
)

@Serializable
data class SuggestedProfileDto(
    val firstName: String? = null,
    val lastName: String? = null,
    val avatarUrl: String? = null,
)

@Serializable
data class OAuthResultDto(
    val status: String,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresIn: Long? = null,
    val sessionId: String? = null,
    val user: UserDto? = null,
    val accounts: List<AccountSummaryDto> = emptyList(),
    val registrationToken: String? = null,
    val provider: String? = null,
    val email: String? = null,
    val emailVerified: Boolean? = null,
    val emailRequired: Boolean? = null,
    val suggested: SuggestedProfileDto? = null,
)

@Serializable
data class CompleteRegistrationRequest(
    val registrationToken: String,
    val firstName: String,
    val lastName: String,
    val email: String? = null,
    val acceptTerms: Boolean = true,
    val acceptPrivacyPolicy: Boolean = true,
    val locale: String? = null,
    val timezone: String? = null,
)

@Serializable
data class LocalAccessDto(
    val enabled: Boolean = true,
    val configured: Boolean = false,
    val email: String? = null,
)

@Serializable
data class LinkedProviderDto(
    val provider: String,
    val status: String = "ACTIVE",
    val providerEmail: String? = null,
    val linkedAt: String? = null,
    val lastLoginAt: String? = null,
)

@Serializable
data class AccessMethodsResponse(
    val local: LocalAccessDto = LocalAccessDto(),
    val providers: List<LinkedProviderDto> = emptyList(),
    val linkingEnabled: Boolean = true,
)

@Serializable
data class LinkProviderRequest(
    val returnChallenge: String? = null,
    val currentPassword: String? = null,
)

@Serializable
data class LinkStartResponse(
    val provider: String,
    val challengeId: String? = null,
    val nonce: String? = null,
    val serverClientId: String? = null,
    val transactionId: String? = null,
    val authorizationUrl: String? = null,
    val expiresIn: Int = 600,
)

@Serializable
data class UnlinkResponse(
    val provider: String,
    val status: String = "DISCONNECTED",
    val remainingMethods: Int = 0,
)

@Serializable
data class SetupPasswordRequest(
    val newPassword: String,
    val confirmPassword: String,
    val currentPassword: String? = null,
)

@Serializable
data class SetupPasswordResponse(val configured: Boolean = true)
