# Gateway State Machine

`GatewayState` (15 states) describes the client transport. Only `READY` means the
server accepted the handshake and the device is fully operational.

```
IDLE
 ├─ (no device link) ──────────────▶ WAITING_LINK
 ├─ (no SMS permission) ───────────▶ PERMISSION_REQUIRED
 └─ enabled ──▶ CONNECTING ─▶ AUTHENTICATING ─▶ HANDSHAKING ─▶ CONNECTED ─▶ READY
                      │                │              │                       │
                      │                │              └─ timeout/close ──▶ RECONNECTING
                      │                └─ 4401 ──▶ token refresh ──▶ RECONNECTING / ERROR
                      └─ no network ──▶ NETWORK_UNAVAILABLE ──▶ CONNECTING

READY ── user stops ──▶ STOPPED
READY ── server pause ──▶ STOPPED (adminPaused)
READY ── 4403 ──▶ REVOKED
READY ── heartbeat timeout / drop ──▶ RECONNECTING ──▶ CONNECTING …
any ── service destroyed ──▶ STOPPED
```

| state | meaning | reconnects? |
| --- | --- | --- |
| `IDLE` | process start, nothing restored yet | no |
| `WAITING_LINK` | device credentials missing | no (until linked) |
| `PERMISSION_REQUIRED` | SMS permission missing | no (until granted) |
| `NETWORK_UNAVAILABLE` | offline, polling every 5 s | yes, on network |
| `CONNECTING` | first attempt | n/a |
| `AUTHENTICATING` | token ready, upgrading | n/a |
| `HANDSHAKING` | hello sent, waiting welcome | n/a |
| `CONNECTED` | socket open, pre-ready bookkeeping | n/a |
| `READY` | welcome received, heartbeats running | n/a |
| `DEGRADED` | reserved for partial functionality | n/a |
| `RECONNECTING` | backoff in progress | yes |
| `STOPPING` | transient during shutdown | no |
| `STOPPED` | manual stop, admin pause or link loss | no |
| `REVOKED` | device revoked | no (terminal) |
| `ERROR` | unrecoverable without user action | via retry button |

## Invariants

- `connectionId` is only present while `READY`.
- `manualEnabled` survives process death and is restored by `initialize()`.
- `adminPaused` blocks reconnection even when `manualEnabled` is true.
- `REVOKED` clears `manualEnabled`.
- Every transition is persisted (single-row state table) and recorded as a
  connection event (`state.name` + reason).
