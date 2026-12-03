package com.jaquisoft.jaquisms.core.network.auth

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Retrofit contract for the Phase 03 API (base URL ends with /api/v1/). */
interface AuthApi {

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<RegisterResponse>

    @POST("auth/verify-email")
    suspend fun verifyEmail(@Body body: VerifyEmailRequest): Response<VerifiedResponse>

    @POST("auth/resend-verification")
    suspend fun resendVerification(@Body body: ResendVerificationRequest): Response<RequestedResponse>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<LoginResponse>

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): Response<TokenPairDto>

    @POST("auth/logout")
    suspend fun logout(): Response<LoggedOutResponse>

    @POST("auth/logout-all")
    suspend fun logoutAll(): Response<RevokedCountResponse>

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): Response<RequestedResponse>

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): Response<ResetResponse>

    @GET("auth/sessions")
    suspend fun sessions(): Response<List<SessionDto>>

    @DELETE("auth/sessions/{sessionId}")
    suspend fun revokeSession(@Path("sessionId") sessionId: String): Response<RevokedResponse>

    @GET("users/me")
    suspend fun me(): Response<MeResponse>

    @PATCH("users/me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): Response<UserEnvelope>

    @POST("users/me/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<ChangedResponse>

    @POST("users/me/change-email")
    suspend fun changeEmail(@Body body: ChangeEmailRequest): Response<RequestedResponse>

    @POST("users/me/verify-email-change")
    suspend fun verifyEmailChange(@Body body: VerifyEmailChangeRequest): Response<ChangedResponse>

    @GET("accounts")
    suspend fun accounts(): Response<AccountsEnvelope>

    @POST("accounts")
    suspend fun createAccount(@Body body: CreateAccountRequest): Response<AccountEnvelope>

    @GET("accounts/{accountId}")
    suspend fun account(@Path("accountId") accountId: String): Response<AccountEnvelope>

    @PATCH("accounts/{accountId}")
    suspend fun updateAccount(
        @Path("accountId") accountId: String,
        @Body body: UpdateAccountRequest,
    ): Response<AccountEnvelope>

    @GET("accounts/{accountId}/permissions")
    suspend fun permissions(@Path("accountId") accountId: String): Response<PermissionsResponse>

    @GET("accounts/{accountId}/members")
    suspend fun members(@Path("accountId") accountId: String): Response<MembersResponse>

    @PATCH("accounts/{accountId}/members/{memberId}")
    suspend fun updateMemberRole(
        @Path("accountId") accountId: String,
        @Path("memberId") memberId: String,
        @Body body: UpdateMemberRoleRequest,
    ): Response<MemberEnvelope>

    @DELETE("accounts/{accountId}/members/{memberId}")
    suspend fun removeMember(
        @Path("accountId") accountId: String,
        @Path("memberId") memberId: String,
    ): Response<RemovedResponse>

    @GET("accounts/{accountId}/invitations")
    suspend fun invitations(@Path("accountId") accountId: String): Response<InvitationsResponse>

    @POST("accounts/{accountId}/invitations")
    suspend fun createInvitation(
        @Path("accountId") accountId: String,
        @Body body: CreateInvitationRequest,
    ): Response<InvitationEnvelope>

    @POST("accounts/{accountId}/invitations/{invitationId}/resend")
    suspend fun resendInvitation(
        @Path("accountId") accountId: String,
        @Path("invitationId") invitationId: String,
    ): Response<InvitationEnvelope>

    @DELETE("accounts/{accountId}/invitations/{invitationId}")
    suspend fun revokeInvitation(
        @Path("accountId") accountId: String,
        @Path("invitationId") invitationId: String,
    ): Response<RevokedResponse>

    @POST("invitations/accept")
    suspend fun acceptInvitation(@Body body: AcceptInvitationRequest): Response<AcceptInvitationResponse>

    @GET("accounts/{accountId}/audit")
    suspend fun audit(
        @Path("accountId") accountId: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("action") action: String? = null,
    ): Response<AuditResponse>

    @GET("auth/providers")
    suspend fun providers(): Response<ProvidersResponse>

    @POST("auth/oauth/google/challenge")
    suspend fun googleChallenge(@Body body: GoogleChallengeRequest): Response<GoogleChallengeResponse>

    @POST("auth/oauth/google")
    suspend fun googleLogin(@Body body: GoogleLoginRequest): Response<OAuthResultDto>

    @POST("auth/oauth/github/start")
    suspend fun githubStart(@Body body: GithubStartRequest): Response<GithubStartResponse>

    @POST("auth/oauth/exchange")
    suspend fun oauthExchange(@Body body: OAuthExchangeRequest): Response<OAuthResultDto>

    @POST("auth/oauth/complete-registration")
    suspend fun completeRegistration(
        @Body body: CompleteRegistrationRequest,
    ): Response<OAuthResultDto>

    @GET("users/me/auth-providers")
    suspend fun accessMethods(): Response<AccessMethodsResponse>

    @POST("users/me/auth-providers/{provider}/link")
    suspend fun linkProvider(
        @Path("provider") provider: String,
        @Body body: LinkProviderRequest,
    ): Response<LinkStartResponse>

    @DELETE("users/me/auth-providers/{provider}")
    suspend fun unlinkProvider(@Path("provider") provider: String): Response<UnlinkResponse>

    @POST("users/me/password/setup")
    suspend fun setupPassword(@Body body: SetupPasswordRequest): Response<SetupPasswordResponse>
}