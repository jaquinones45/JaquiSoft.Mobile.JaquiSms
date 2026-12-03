# Reconnection Strategy

Reconnection is deterministic and never fights the server.

## Trigger matrix

| event | action |
| --- | --- |
| socket fails / closes unexpectedly | RECONNECTING, backoff |
| no heartbeat ack for 3 rounds | close socket, backoff |
| `4401 AUTHENTICATION_FAILED` | refresh token once (single-flight); reconnect if renewed, else backoff |
| `4409 CONNECTION_REPLACED` | wait 5 s, reconnect once; if replaced again, keep backing off |
| `4408 HEARTBEAT_TIMEOUT` | backoff and reconnect |
| `1001 GOING_AWAY` / `1013 TRY_AGAIN_LATER` | backoff and reconnect |
| `1000 NORMAL` (server intent) | stop transport; do not reconnect |
| `4403 DEVICE_REVOKED` | state `REVOKED`; do not reconnect |
| network lost | `NETWORK_UNAVAILABLE`, poll every 5 s, `NetworkCallback` wakes the loop |
| manual stop | `STOPPED`; never reconnect until the user enables it |
| administrative pause | `STOPPED`; reconnects only on `server.device.resumed` |
| token unavailable after refresh | `ERROR`, backoff |

## Backoff

`GatewayBackoff.delayMillis(attempt)`:

- base 1 000 ms, doubling per attempt (`1 s, 2 s, 4 s, …`);
- capped at 60 000 ms;
- uniform jitter 0–750 ms added;
- attempt counter resets after a READY connection.

This satisfies the "1 s ×2 to 60 s with jitter" policy without thundering herds.

## Generation fencing

Each attempt increments a local generation. Callbacks from a previous socket
(`onOpen`, `onEnvelope`, `onClosed`, `onFailure`) are ignored when their generation
is stale. This prevents duplicate handshakes and ghost heartbeats.

## Single-flight token renewal

When the access token is near expiry (60 s margin) or the server closes with 4401,
`DeviceRefreshService.refresh()` runs behind a `Mutex`. Concurrent triggers share
one HTTP refresh; failures produce one short retry, then backoff.

## What is never done

- No fixed 1 s hot loop.
- No reconnection after manual stop or admin pause.
- No reliance on WorkManager to hold a socket.
- No `START_STICKY` as a recovery guarantee.
- No TLS validation disabled to "get through".
