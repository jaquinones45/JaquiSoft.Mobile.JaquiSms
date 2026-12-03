# Android Compatibility Matrix

Minimum SDK 26 (Android 8.0), target/compile SDK 35 (Android 15).

| capability | 26–27 | 28 | 29 (10) | 30 (11) | 31 (12) | 33 (13) | 34 (14) | 35 (15) | notes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Foreground service start | OK | OK | OK | OK | OK | OK | OK | restricted | started from foreground UI only |
| `foregroundServiceType` | n/a | n/a | required attribute | declared | declared | declared | declared | `dataSync` enforced by policy | manifest declares `dataSync` |
| FGS from background | allowed | allowed | allowed | allowed | discouraged | discouraged | forbidden (exceptions) | forbidden (exceptions) | worker swallows denial |
| `POST_NOTIFICATIONS` | n/a | n/a | n/a | n/a | n/a | runtime permission | runtime | runtime | requested in UI |
| `RECEIVE_BOOT_COMPLETED` | declared, receiver disabled | same | same | same | same | same | same | restricted | opt-in only |
| WorkManager periodic 15 min | OK | OK | OK | OK | OK | OK | OK | OK | inexact |
| `NetworkCallback` | OK | OK | OK | OK | OK | OK | OK | OK | default network |
| OkHttp WebSocket | OK | OK | OK | OK | OK | OK | OK | OK | TLS 1.2+ |
| Room v4 | OK | OK | OK | OK | OK | OK | OK | OK | migration 3→4 tested |
| SMS permission model | `SEND_SMS` runtime | same | same | same | same | same | same | same | no READ/RECEIVE SMS |
| Dual SIM APIs | partial | partial | multi-SIM | multi-SIM | multi-SIM | multi-SIM | multi-SIM | multi-SIM | degrades gracefully |
| Cleartext http | blocked by default | blocked | blocked | blocked | blocked | blocked | blocked | blocked | dev uses HTTPS or network config |

## Validation status

- Unit tests run on the JVM (Robolectric 4.14.1, SDK 33).
- `assembleDebug` produces the APK on every build.
- **Physical device results are not claimed.** See PHYSICAL_DEVICE_TEST_PLAN.md:
  the matrix above documents platform constraints, not measured outcomes.
