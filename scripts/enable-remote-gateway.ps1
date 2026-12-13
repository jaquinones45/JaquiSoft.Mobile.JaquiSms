#Requires -Version 5.1
<#
.SYNOPSIS
Habilita o revoca la autorizacion de gateway remoto de un dispositivo JaquiSMS.

.DESCRIPTION
Llama a PATCH /devices/{deviceId}/settings con {"gatewayEnabled":true} usando la
sesion de usuario (JWT) del dueno/admin de la cuenta. La API Key de JaquiLead no
puede habilitar el gateway remoto: el servidor solo acepta esta ruta con sesion
de usuario y el permiso devices:manage.

La contrasena y el JWT solo viven en memoria; nunca se imprimen ni se escriben
en disco. La contrasena se solicita con Read-Host -AsSecureString.

Si no indicas -AccountId o -DeviceId, el script lista las opciones y permite
elegir por numero o por id.

.PARAMETER BaseUrl
Raiz de la API con version. Por defecto produccion.

.PARAMETER AccountId
Id publico de la cuenta (jqs_acc_...). Opcional.

.PARAMETER DeviceId
Id publico del dispositivo (jqs_dev_...). Opcional.

.PARAMETER Revoke
Deshabilita el gateway remoto (gatewayEnabled=false).

.PARAMETER DryRun
Muestra la operacion sin llamar al PATCH.

.EXAMPLE
powershell -ExecutionPolicy Bypass -File .\scripts\enable-remote-gateway.ps1

.EXAMPLE
powershell -ExecutionPolicy Bypass -File .\scripts\enable-remote-gateway.ps1 -Revoke
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = 'https://jaquisms.api.jaquisoft.com/api/v1',
    [string]$AccountId,
    [string]$DeviceId,
    [switch]$Revoke,
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
try { [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 } catch { }

function Invoke-Json {
    param(
        [Parameter(Mandatory)][ValidateSet('GET', 'POST', 'PATCH')][string]$Method,
        [Parameter(Mandatory)][string]$Uri,
        [hashtable]$Headers,
        [string]$Body
    )
    $arguments = @{ Method = $Method; Uri = $Uri }
    if ($Headers) { $arguments.Headers = $Headers }
    if ($Body) {
        $arguments.ContentType = 'application/json'
        $arguments.Body = $Body
    }
    try {
        return Invoke-RestMethod @arguments
    } catch {
        $response = $_.Exception.Response
        $status = $null
        $detail = $_.ErrorDetails.Message
        if ($response) {
            try { $status = [int]$response.StatusCode } catch { }
            if (-not $detail) {
                try {
                    $stream = $response.GetResponseStream()
                    if ($stream) {
                        $reader = New-Object System.IO.StreamReader($stream)
                        $detail = $reader.ReadToEnd()
                        $reader.Dispose()
                    }
                } catch { }
            }
        }
        if ($status) { throw "HTTP $status`: $detail" }
        throw $_.Exception.Message
    }
}

function Select-FromList {
    param(
        [Parameter(Mandatory)][string]$Prompt,
        [Parameter(Mandatory)][array]$Items,
        [Parameter(Mandatory)][scriptblock]$Label
    )
    for ($i = 0; $i -lt $Items.Count; $i += 1) {
        Write-Host ('  [{0}] {1}' -f ($i + 1), (& $Label $Items[$i]))
    }
    while ($true) {
        $answer = Read-Host $Prompt
        if ($answer -match '^\d+$') {
            $index = [int]$answer - 1
            if ($index -ge 0 -and $index -lt $Items.Count) { return $Items[$index] }
        }
        $match = @($Items | Where-Object { $_.id -eq $answer }) | Select-Object -First 1
        if ($match) { return $match }
        Write-Host '  Opcion invalida. Usa el numero de la lista o el id completo.' -ForegroundColor Yellow
    }
}

$accessToken = $null
$password = $null
$email = $null
$login = $null
$authHeaders = $null
$headers = $null
$bstr = [IntPtr]::Zero

try {
    Write-Host 'JaquiSMS - autorizacion de gateway remoto' -ForegroundColor Cyan
    Write-Host "API: $BaseUrl"
    if ($Revoke) {
        Write-Host 'Modo: REVOCAR gateway remoto' -ForegroundColor Yellow
    } else {
        Write-Host 'Modo: HABILITAR gateway remoto'
    }

    $email = Read-Host 'Email de la cuenta JaquiSMS'
    $secure = Read-Host 'Contrasena' -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    $bstr = [IntPtr]::Zero

    Write-Host 'Iniciando sesion...'
    try {
        $login = Invoke-Json -Method POST -Uri "$BaseUrl/auth/login" -Body (@{
            email = $email
            password = $password
        } | ConvertTo-Json)
    } finally {
        $password = $null
    }
    if (-not $login.accessToken) { throw 'La API no devolvio accessToken.' }
    $accessToken = $login.accessToken
    $authHeaders = @{ Authorization = "Bearer $accessToken" }

    Write-Host 'Cuentas disponibles:'
    $accounts = @((Invoke-Json -Method GET -Uri "$BaseUrl/accounts" -Headers $authHeaders).accounts)
    if ($accounts.Count -eq 0) { throw 'El usuario no tiene cuentas asociadas.' }
    if (-not $AccountId) {
        if ($accounts.Count -eq 1) {
            $AccountId = $accounts[0].id
            Write-Host ('  Usando la unica cuenta: {0} ({1})' -f $accounts[0].name, $AccountId)
        } else {
            $selected = Select-FromList -Prompt 'Numero de cuenta' -Items $accounts -Label {
                param($a)
                '{0} ({1}) [{2}]' -f $a.name, $a.id, $a.role
            }
            $AccountId = $selected.id
        }
    }
    $headers = @{
        Authorization  = "Bearer $accessToken"
        'X-Account-Id' = $AccountId
    }

    Write-Host 'Dispositivos de la cuenta:'
    $devicesResponse = Invoke-Json -Method GET -Uri "$BaseUrl/devices" -Headers $headers
    # La ruta con JWT devuelve { items, total, page, limit }; la de API Key usa { devices }.
    $devices = @($devicesResponse.items)
    if ($devices.Count -eq 0 -and $devicesResponse.devices) {
        $devices = @($devicesResponse.devices)
    }
    if ($devices.Count -eq 0) { throw 'No hay dispositivos registrados en esa cuenta.' }
    $devices | Format-Table id, name, status, connectionStatus -AutoSize
    if (-not $DeviceId) {
        if ($devices.Count -eq 1) {
            $DeviceId = $devices[0].id
            Write-Host ('  Usando el unico dispositivo: {0} ({1})' -f $devices[0].name, $DeviceId)
        } else {
            $selected = Select-FromList -Prompt 'Numero de dispositivo' -Items $devices -Label {
                param($d)
                '{0} ({1}) - {2}/{3}' -f $d.name, $d.id, $d.status, $d.connectionStatus
            }
            $DeviceId = $selected.id
        }
    }

    $target = @($devices | Where-Object { $_.id -eq $DeviceId }) | Select-Object -First 1
    if (-not $target) { throw "El dispositivo $DeviceId no pertenece a la cuenta $AccountId." }
    Write-Host ('Dispositivo: {0} ({1}) estado {2}/{3}' -f $target.name, $target.id, $target.status, $target.connectionStatus)

    $body = if ($Revoke) { '{"gatewayEnabled":false}' } else { '{"gatewayEnabled":true}' }
    if ($DryRun) {
        Write-Host "[DryRun] PATCH $BaseUrl/devices/$DeviceId/settings $body" -ForegroundColor Yellow
        return
    }

    Write-Host 'Actualizando autorizacion en el servidor...'
    $result = Invoke-Json -Method PATCH -Uri "$BaseUrl/devices/$DeviceId/settings" -Headers $headers -Body $body
    if ($result.device.settings.gatewayEnabled -eq $true) {
        Write-Host 'Gateway remoto AUTORIZADO en el servidor.' -ForegroundColor Green
        Write-Host 'Siguiente: en el telefono activa el gateway (Conexion) y la autorizacion local en Ajustes > Avanzadas > SMS remotos; luego repite Probar conexion en JaquiLead.'
    } else {
        Write-Host 'Gateway remoto DESHABILITADO en el servidor.' -ForegroundColor Yellow
    }
} catch {
    $message = $_.Exception.Message
    switch -Regex ($message) {
        'HTTP 409' {
            Write-Host 'REMOTE_SMS_ENABLED esta desactivado en el servidor (409 SMS_REMOTE_DISABLED).' -ForegroundColor Red
            Write-Host 'Activa el flag en el entorno del backend y vuelve a ejecutar.' -ForegroundColor Red
        }
        'HTTP 403' {
            Write-Host 'Tu rol en la cuenta no tiene devices:manage; se requiere OWNER o ADMIN.' -ForegroundColor Red
        }
        'HTTP 404' {
            Write-Host 'La cuenta o el dispositivo no existen en ese contexto.' -ForegroundColor Red
        }
        'HTTP 401' {
            Write-Host 'Credenciales invalidas o sesion rechazada.' -ForegroundColor Red
        }
        default {
            Write-Host "Error: $message" -ForegroundColor Red
        }
    }
    exit 1
} finally {
    $password = $null
    $email = $null
    $accessToken = $null
    $login = $null
    $authHeaders = $null
    $headers = $null
    if ($bstr -ne [IntPtr]::Zero) {
        try { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) } catch { }
    }
}
