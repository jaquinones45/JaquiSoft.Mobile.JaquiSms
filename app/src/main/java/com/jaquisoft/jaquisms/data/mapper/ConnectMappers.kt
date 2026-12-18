package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.network.connect.ConnectApplicationDto
import com.jaquisoft.jaquisms.core.network.connect.ConnectConnectionDto
import com.jaquisoft.jaquisms.core.network.connect.ConnectDeviceRefDto
import com.jaquisoft.jaquisms.core.network.connect.ConnectRequestDto
import com.jaquisoft.jaquisms.core.network.connect.ConnectResolveResponse
import com.jaquisoft.jaquisms.core.network.connect.ConnectSimRefDto
import com.jaquisoft.jaquisms.domain.model.ConnectApplication
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionStatus
import com.jaquisoft.jaquisms.domain.model.ConnectDeviceRef
import com.jaquisoft.jaquisms.domain.model.ConnectRequestInfo
import com.jaquisoft.jaquisms.domain.model.ConnectRequestStatus
import com.jaquisoft.jaquisms.domain.model.ConnectResolvedRequest
import com.jaquisoft.jaquisms.domain.model.ConnectSimRef

fun ConnectApplicationDto.toDomain(): ConnectApplication = ConnectApplication(
    code = code,
    name = name.ifBlank { DEFAULT_APPLICATION_NAME },
)

fun ConnectDeviceRefDto.toDomain(): ConnectDeviceRef = ConnectDeviceRef(
    id = id,
    name = name.ifBlank { DEFAULT_DEVICE_NAME },
)

fun ConnectSimRefDto.toDomain(): ConnectSimRef = ConnectSimRef(
    id = id,
    name = name.ifBlank { DEFAULT_SIM_NAME },
    operator = operator,
)

fun ConnectResolveResponse.toDomain(): ConnectResolvedRequest = ConnectResolvedRequest(
    requestId = requestId,
    status = ConnectRequestStatus.fromApi(status),
    application = application.toDomain(),
    accountName = accountName,
    device = device?.toDomain(),
    sim = sim?.toDomain(),
    requestedScopes = requestedScopes,
    expiresAt = expiresAt,
    expiresIn = expiresIn,
    approvalExpiresAt = approvalExpiresAt,
)

fun ConnectRequestDto.toDomain(): ConnectRequestInfo = ConnectRequestInfo(
    requestId = requestId,
    status = ConnectRequestStatus.fromApi(status),
    application = application.toDomain(),
    accountName = accountName,
    device = device?.toDomain(),
    sim = sim?.toDomain(),
    expiresAt = expiresAt,
    approvalExpiresAt = approvalExpiresAt,
    authorizedAt = authorizedAt,
    connectedAt = connectedAt,
    connectionId = connectionId,
    failureCode = failureCode,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ConnectConnectionDto.toDomain(): ConnectConnectionInfo = ConnectConnectionInfo(
    id = id,
    application = application.toDomain(),
    status = ConnectConnectionStatus.fromApi(status),
    device = device?.toDomain(),
    sim = sim?.toDomain(),
    managedAutomatically = managedAutomatically,
    credentialVersion = credentialVersion,
    connectedAt = connectedAt,
    lastVerifiedAt = lastVerifiedAt,
    pausedAt = pausedAt,
    suspendedAt = suspendedAt,
    revokedAt = revokedAt,
    suspensionReason = suspensionReason,
    lastError = lastError,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private const val DEFAULT_APPLICATION_NAME = "JaquiLead"
private const val DEFAULT_DEVICE_NAME = "Teléfono"
private const val DEFAULT_SIM_NAME = "SIM"
