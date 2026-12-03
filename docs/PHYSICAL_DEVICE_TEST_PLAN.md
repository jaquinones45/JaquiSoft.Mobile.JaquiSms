# Physical Device Test Plan

These checks require real hardware. **None of them are reported as executed in this
phase** unless a device was actually available; results must be recorded honestly.

## Devices to cover

| profile | example | why |
| --- | --- | --- |
| Android 8/9 | API 26–28 phone | oldest supported runtime |
| Android 12 | stock/OEM | FGS restrictions tightening |
| Android 13 | stock | `POST_NOTIFICATIONS` runtime permission |
| Android 14/15 | stock | strict FGS-from-background policy |
| OEM aggressive battery (Xiaomi/Samsung/Oppo) | vendor ROM | service kills, autostart settings |
| Dual SIM device | any | SIM selection + `selectedSimAvailable` |

## Scenario per device

1. Register device, grant SMS + phone state, select a SIM.
2. Enable the gateway: FGS notification appears with `CONNECTING → READY`.
3. Server shows `ONLINE` with recent evidence within ~30 s.
4. Disable Wi-Fi, enable mobile data: `NETWORK_UNAVAILABLE → READY` without user
   action.
5. Airplane mode 2 minutes: reconnect after disabling with backoff, no crash.
6. Kill the app from recents: FGS stops, state `STOPPED`; opening the app with the
   switch on restores connectivity.
7. Manual stop from the notification: `STOPPED`; server never restarts it.
8. Admin pause from backend: device stops; admin resume reconnects.
9. Revoke device from backend: `REVOKED`, switch turns off, further attempts fail
   with 403 and stop.
10. Command `PING` and `REQUEST_DIAGNOSTICS` from backend: ACK then COMPLETED
    observed in history; diagnostics appear in backend.
11. Permission revocation (Settings → Apps → revoke SMS): state
    `PERMISSION_REQUIRED`, no crash, re-grant returns to `READY`.
12. Overnight idle on charger: heartbeats continue; no duplicate sockets; presence
    stays ONLINE.
13. Reboot with boot recovery disabled: nothing starts until the user opens the app.
14. Battery saver on: observe delayed heartbeats and eventual reconnect; document
    vendor-specific behavior.

## Evidence to capture

- Screen recording of the gateway screen transitions.
- `connectionStatus` from `GET /api/v1/integrations/devices/:id/status` at each step.
- Notification screenshots (no secrets visible).
- Logcat filtered by app tag (tokens must not appear).

## Reporting rule

Record a table per device: model, Android version, OEM skin, result per step.
Unperformed steps are marked "not executed", never assumed.
