# SMS Job Processor (Phase 06)

Procesador de trabajos de envío remoto en el dispositivo. Orquesta la reclamación HTTPS, la guarda de
ejecución, el envío nativo por SIM, la persistencia de resultados y la sincronización idempotente.

Archivos principales:

| Archivo | Rol |
|---|---|
| `data/engine/RemoteSmsJobManager.kt` | Orquestador completo (claim → accept → start → submit → resultados) |
| `data/engine/RemoteSmsSyncScheduler.kt` | Programación WorkManager (inicio, periódico 15 min, bajo demanda) |
| `data/engine/RemoteSmsHintHandler.kt` | Reacción a hints WS |
| `workers/RemoteSmsSyncWorker.kt` | Worker Hilt: recuperación + sincronización + procesamiento |
| `data/repository/RemoteSmsRepository.kt` | Contrato HTTP, outbox local de eventos y persistencia |
| `core/database/dao/RemoteSmsDaos.kt` | DAOs de jobs, intentos, segmentos y eventos |

## Ciclo `processPending()`

1. **Guarda de ejecución** (`RemoteSmsExecutionGuard`). Si bloquea, no se reclama nada y se devuelve el
   motivo (`NOT_LINKED`, `GATEWAY_DISABLED`, `NOT_READY`, `PERMISSIONS`, `ENGINE_DISABLED`,
   `EXECUTION_NOT_AUTHORIZED`, `REMOTE_NOT_AVAILABLE`, `SEND_WINDOW`, `NO_SIM`).
2. `refreshServerSettings()`: lee `device/me` para confirmar `gatewayEnabled`, `remoteSmsAvailable`,
   ventana de envío y límites vigentes en el servidor.
3. `syncResults()`: sube pendientes acumulados offline.
4. Bucle de reclamo (máximo 3 rondas; termina cuando el servidor no entrega más).
5. Sincronización final.

Todo el ciclo está serializado con un `Mutex`; no hay dos ciclos concurrentes en el proceso.

## Ejecución de un trabajo (`executeClaim`)

1. Rechazo local si `estimatedSegments > maxSegmentsPerMessage`.
2. Resolución de SIM sin sustituto arbitrario (ver `SMS_MULTIPART_AND_SIM.md`).
3. Persistencia local del trabajo `CLAIMED` (idempotente: no pisa un trabajo ya avanzado).
4. `accept` HTTPS → token de ejecución **en memoria** (nunca en Room ni en logs).
5. Guarda re-evaluada justo antes de `start`; si ahora bloquea, se abandona sin enviar.
6. `start` HTTPS (a partir de aquí no hay cancelación).
7. Transacción: trabajo `STARTED`, intento `STARTED`, SIM elegida.
8. `submitJob()`: envío real por `SmsManager` a través de `SmsGateway`.

## `submitJob()` y ambigüedad

- Si ya existen segmentos persistidos para el intento (caída previa) → `UNKNOWN`
  (`INTERRUPTED_BEFORE_RESEND`). **Nunca se reenvía automáticamente.**
- Los segmentos se persisten **antes** de `submitRemote`, con códigos de callback únicos derivados de
  `MAX(rowid)` y máscara positiva (índice único `callbackCode`).
- `Accepted` → segmentos `SUBMITTED`, se purga el contenido (destinatario/cuerpo) del dispositivo.
- `Rejected` → fallo definitivo con el código devuelto.
- Excepción durante el envío → `UNKNOWN`. No hay botón ni flujo de reenvío para `UNKNOWN` ni parciales.

## Callbacks

`RemoteSmsSendReceiver` recibe `PendingIntent` de envío y entrega, busca el segmento por
`callbackCode` y delega en `RemoteSmsJobManager.onSegmentCallback`. Ver `SMS_CALLBACKS_AND_SYNC.md`.

## Recuperación (`recover()`)

Al arrancar la app o el worker:

- Reintenta sincronizaciones interrumpidas (`recoverInterruptedSync`).
- Reservas vencidas → intento/trabajo `EXPIRED`.
- Segmentos `SUBMITTED` más antiguos que 10 minutos → `UNKNOWN` + evento de snapshot.
- Trabajos con intento `STARTED` sin segmentos o con segmentos no terminales → `UNKNOWN`
  (`INTERRUPTED_AFTER_START`).

## Disparadores

- Hint WS `sms.jobs.available` (bajo demanda, con debounce por trabajo único).
- `onWelcome` del gateway (cubre periodos inactivos).
- Worker periódico de 15 minutos (tolerancia offline).
- Botón "Ejecutar ahora"/"Sincronizar" en la pantalla de envíos remotos.
