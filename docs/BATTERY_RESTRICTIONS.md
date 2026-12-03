# Battery Restrictions

Android aggressively manages background work. JaquiSMS accepts these rules instead
of trying to bypass them.

## What the app does

- Runs the gateway in a visible `dataSync` foreground service while the user keeps
  the switch on.
- Uses inexact, unique 15-minute periodic WorkManager recovery.
- Uses a `NetworkCallback` to wake the reconnect loop when connectivity returns.
- Keeps heartbeats light (one every 30 s, small JSON).

## What the app does NOT do

- No automatic battery-optimization exemption request. The user may grant it in
  system settings; the app never opens that dialog on its own.
- No permanent wakelocks.
- No exact alarms solely to keep the process alive.
- No `START_STICKY` as a recovery guarantee.
- No hidden always-on service.
- No job chaining to evade Doze/App Standby limits.

## Expected behavior under restrictions

| situation | result |
| --- | --- |
| OS stops the FGS | state becomes `STOPPED`; recovery worker may restart it in a later window |
| Doze / App Standby | heartbeats may be delayed; socket can time out server-side (`4408`) and reconnect later |
| Background start forbidden | worker finishes quietly; user sees the gateway stopped until the app is opened |
| Notification permission denied | FGS still runs per OS policy but may be less visible |

## User guidance (also in GATEWAY_RUNTIME.md)

- Keep the phone charging for long sessions.
- Allow background activity in OEM battery settings if the gateway must stay up.
- The status screen always shows the real state; the app never claims a connection
  it does not have.
