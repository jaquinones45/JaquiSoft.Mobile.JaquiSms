# Gateway Runtime (Android)

`GatewayManager` is the single owner of the device gateway on the phone. It is a
Hilt singleton; the foreground service only hosts it and the UI only observes it.

## Responsibilities

- Keep the manual intent (`manualEnabled`) sticky across restarts and process death.
- Open exactly one authenticated WebSocket per connection generation.
- Perform the `device.hello → server.welcome → device.ready` handshake.
- Send heartbeats at the server-provided interval and detect missed acks.
- Apply configuration, run allow-listed commands, record history.
- Reconnect with exponential backoff + jitter while the user intent is active.
- Never reconnect after a manual stop, an administrative pause or a revocation.

## Components

| component | file | role |
| --- | --- | --- |
| `GatewayManager` | `core/gateway/GatewayManager.kt` | FSM, loop, heartbeat, commands |
| `DeviceGatewaySocket` | `core/gateway/DeviceGatewaySocket.kt` | OkHttp WebSocket, header auth |
| `GatewayProtocol` | `core/gateway/GatewayProtocol.kt` | envelope, events, DTOs, close codes |
| `GatewayBackoff` | `core/gateway/GatewayBackoff.kt` | 1 s ×2 → 60 s + jitter (≤ 750 ms) |
| `GatewayService` | `core/gateway/GatewayService.kt` | `dataSync` foreground service |
| `GatewayRecoveryWorker` | `workers/GatewayRecoveryWorker.kt` | complementary recovery |
| `GatewayRepository` | `data/repository/GatewayRepository.kt` | Room + REST access |
| Room entities | `core/database/entity/GatewayEntities.kt` | state, config, events, commands, diagnostics |

## Intent and pause rules

- `manualEnabled = true` only after the user flips the switch (dashboard or gateway
  screen) and the device is linked with SMS permission.
- `manualEnabled = false` is final: no remote configuration, resume event or
  recovery worker restarts the gateway until the user enables it again.
- `adminPaused = true` (server `server.device.paused`) blocks reconnection even with
  user intent. Only `server.device.resumed` clears it.
- `REVOKED` stops everything and disables the switch.

## Persistence

Persisted in Room (database v4): runtime state (single row), last configuration,
connection lifecycle events, command history and the latest diagnostics snapshot.
Tokens never enter Room; the access token is read from encrypted storage at
connect time.

## Data flow

```
GatewayService (FGS) ── initialize()/observe state ──▶ GatewayManager
Dashboard / Gateway screen ── setManualEnabled ──▶ GatewayManager ──▶ FGS start/stop
GatewayManager ── REST (Retrofit) ──▶ /device/me/* endpoints
GatewayManager ── Room ──▶ history UI
```

The app never opens an inbound port; all traffic is device-initiated.
