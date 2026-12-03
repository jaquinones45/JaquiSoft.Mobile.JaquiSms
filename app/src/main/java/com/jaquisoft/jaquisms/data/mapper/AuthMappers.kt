package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.auth.AccountDetails
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.AccountSettings
import com.jaquisoft.jaquisms.core.auth.AccountSummary
import com.jaquisoft.jaquisms.core.auth.AuditEntry
import com.jaquisoft.jaquisms.core.auth.AuthUser
import com.jaquisoft.jaquisms.core.auth.InvitationInfo
import com.jaquisoft.jaquisms.core.auth.MemberInfo
import com.jaquisoft.jaquisms.core.auth.PermissionsInfo
import com.jaquisoft.jaquisms.core.auth.SessionInfo
import com.jaquisoft.jaquisms.core.network.auth.AccountDetailsDto
import com.jaquisoft.jaquisms.core.network.auth.AccountSettingsDto
import com.jaquisoft.jaquisms.core.network.auth.AccountSummaryDto
import com.jaquisoft.jaquisms.core.network.auth.AuditEntryDto
import com.jaquisoft.jaquisms.core.network.auth.InvitationDto
import com.jaquisoft.jaquisms.core.network.auth.MemberDto
import com.jaquisoft.jaquisms.core.network.auth.PermissionsResponse
import com.jaquisoft.jaquisms.core.network.auth.SessionDto
import com.jaquisoft.jaquisms.core.network.auth.UserDto

fun UserDto.toDomain(): AuthUser = AuthUser(
    id = id,
    firstName = firstName,
    lastName = lastName,
    email = email,
    emailVerified = emailVerified,
    avatarUrl = avatarUrl,
    hasPassword = hasPassword,
    lastAuthProvider = lastAuthProvider,
    locale = locale,
    timezone = timezone,
)

fun AccountSummaryDto.toDomain(): AccountSummary = AccountSummary(
    id = id,
    name = name,
    role = AccountRole.fromStorage(role),
    status = status,
)

fun AccountSettingsDto.toDomain(): AccountSettings = AccountSettings(
    defaultCountry = defaultCountry,
    timezone = timezone,
    locale = locale,
)

fun AccountDetailsDto.toDomain(): AccountDetails = AccountDetails(
    id = id,
    name = name,
    status = status,
    role = AccountRole.fromStorage(role),
    settings = settings?.toDomain() ?: AccountSettings(),
)

fun sessionInfo(dto: SessionDto): SessionInfo = SessionInfo(
    id = dto.id,
    deviceName = dto.deviceName,
    platform = dto.platform,
    appVersion = dto.appVersion,
    createdAt = dto.createdAt,
    lastActivityAt = dto.lastActivityAt,
    current = dto.current,
    status = dto.status,
)

fun memberInfo(dto: MemberDto): MemberInfo = MemberInfo(
    id = dto.id,
    userId = dto.userId,
    firstName = dto.firstName,
    lastName = dto.lastName,
    email = dto.email,
    role = AccountRole.fromStorage(dto.role),
    status = dto.status,
    joinedAt = dto.joinedAt,
)

fun invitationInfo(dto: InvitationDto): InvitationInfo = InvitationInfo(
    id = dto.id,
    email = dto.email,
    role = AccountRole.fromStorage(dto.role),
    status = dto.status,
    expiresAt = dto.expiresAt,
    createdAt = dto.createdAt,
    acceptedAt = dto.acceptedAt,
)

fun permissionsInfo(dto: PermissionsResponse): PermissionsInfo = PermissionsInfo(
    accountId = dto.accountId,
    role = AccountRole.fromStorage(dto.role),
    permissions = dto.permissions,
)

fun auditEntry(dto: AuditEntryDto): AuditEntry = AuditEntry(
    id = dto.id ?: dto.requestId ?: dto.createdAt,
    action = dto.action,
    resourceType = dto.resourceType,
    resourceId = dto.resourceId,
    actorUserId = dto.actorUserId,
    requestId = dto.requestId,
    metadata = dto.metadata?.mapValues { (_, value) -> value.toString() },
    createdAt = dto.createdAt,
)