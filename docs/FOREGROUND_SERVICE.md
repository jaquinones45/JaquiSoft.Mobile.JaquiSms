# Foreground Service

`GatewayService` (`core.gateway.GatewayService`) keeps the gateway transport alive
while the user keeps it enabled. It is declared with `foregroundServiceType="dataSync"`.

## Why dataSync

The service synchronizes the device's real-time configuration and state channel
with the backend (heartbeat, configuration, allow-listed commands). It does not
receive push messages — no Firebase, FCM, OneSignal or external push provider is
used anywhere in the project.

## Lifecycle

- `start(context)` uses `ContextCompat.startForegroundService`.
- `onCreate` creates the channel `jaquisms_gateway` ("JaquiSMS Gateway"), calls
  `startForeground` **immediately** with a `CONNECTING` notification, then launches
  `manager.initialize()`.
- The notification is updated on every state transition; it never shows tokens,
  phone numbers or message content.
- `onStartCommand` handles the `GATEWAY_STOP` action (notification action/stop):
  `manager.setManualEnabled(false)` then `stopSelf()`.
- `onDestroy` cancels the scope and calls `manager.shutdown()`.
- Returns `START_NOT_STICKY`. The service is **not** resurrected by the OS and this
  is intentional: recovery is handled by user intent + WorkManager, not by sticky
  restarts.

## Starting rules

- The service is started from the foreground UI (user taps the switch) or by
  `GatewayRecoveryWorker` when the platform allows it.
- It is never started from a background context that the OS forbids; the worker
  swallows `ForegroundServiceStartNotAllowedException` and waits for a better
  window.
- `setManualEnabled` first validates device link + SMS permission; a rejection
  shows the corresponding notice and does not start the service.

## Notifications

- Channel importance `LOW`, no badge, `setOnlyAlertOnce(true)`, ongoing.
- Content: gateway state text only. Tapping opens the app.
- `POST_NOTIFICATIONS` is requested in the UI flow; without it the OS still runs
  the FGS under its own rules, but the notification may not be visible on
  Android 13+.

## Battery expectations

The FGS is visible to the user by design. The OS may still stop it under memory or
battery pressure; the app then reports `STOPPED`, and recovery is best-effort and
visible. No `START_STICKY` tricks, exact alarms or wakelocks are used.
