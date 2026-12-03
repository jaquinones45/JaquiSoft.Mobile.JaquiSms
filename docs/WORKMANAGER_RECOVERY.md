# WorkManager Recovery

WorkManager is **complementary**. It never holds a WebSocket and never chains jobs
to evade execution limits.

## GatewayRecoveryWorker

- Unique periodic work `jaquisms-gateway-recovery`, 15-minute interval, inexact
  (no exact alarms).
- `ExistingPeriodicWorkPolicy.KEEP` — re-enqueueing is idempotent.
- On run: reads the persisted runtime state from Room.
  - `manualEnabled == false` → success (user intent wins).
  - `adminPaused == true` → success.
  - offline → success (wait for connectivity).
  - otherwise → `GatewayService.start(applicationContext)` inside `runCatching`.
- If the OS forbids the start (`ForegroundServiceStartNotAllowedException`), the
  worker succeeds quietly. Recovery then happens when the user opens the app or
  when a later window allows it.

## BootReceiver

- `RECEIVE_BOOT_COMPLETED` receiver is declared **disabled** by default
  (`android:enabled="false"`). It only reacts to `ACTION_BOOT_COMPLETED` and reads
  the preference `jaquisms_gateway_boot/boot_recovery_enabled` (default `false`).
- Enabling boot recovery is an explicit, user-visible opt-in. There is no hidden
  always-on resurrection.

## History cleanup

`HistoryCleanupWorker` (daily) already purges expired SMS history; it now also
purges gateway connection events and command history older than 30 days. No
heartbeat rows exist to purge.

## Constraints respected

- No WorkManager-held socket.
- No artificial job chaining.
- No starting an FGS from the background when the platform forbids it.
- No exact alarms used to keep the process alive.
