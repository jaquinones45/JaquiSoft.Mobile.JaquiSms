# SMS Callbacks & Offline Sync

## Callbacks nativos

`data/engine/RemoteSmsSendReceiver.kt`, registrado no exportado en `AndroidManifest.xml`.

- Canal de notificación: `jaquisms_remote_sms` (nombre `remote_sms_channel_name`).
- Cada segmento enviado recibe un `callbackCode` único (índice único en Room) y dos `PendingIntent`:
  **SENT** y **DELIVERED**.
- Al recibir un callback se localiza el segmento por `callbackCode` y se delega en
  `RemoteSmsJobManager.onSegmentCallback(jobId, attemptId, segmentKey, delivered, resultCode)`.
- Códigos de éxito (`SmsErrorMapper.isSuccess`) → `SENT`/`DELIVERED`; error de envío → `FAILED`; error de
  entrega → `UNKNOWN` con `DELIVERY_<code>`.
- Tras cada callback se encola un evento de snapshot y se intenta sincronizar; si no hay red, el evento
  permanece en Room.
- Notificaciones: sólo para entrega, fallo o estado desconocido; `SENT` simple no notifica.

## Outbox local y sincronización

`RemoteSmsRepository.syncPendingResults()`:

- Toma hasta **50** eventos pendientes ordenados por creación.
- Cada evento lleva un `eventId` generado en el dispositivo (`IdGenerator`), por lo que subir dos veces
  no duplica nada (deduplicación en servidor).
- Reintentos con backoff exponencial acotado a **15 minutos**.
- Códigos permanentes (`SMS_JOB_NOT_FOUND`, `SMS_RESERVATION_INVALID`, etc.) → el evento pasa a
  `DISCARDED`; los transitorios quedan pendientes.
- `recoverInterruptedSync()` devuelve a la cola lo que quedó en estado "en vuelo" por una caída.

## Idempotencia de subida

- `segmentKey = "<jobId>:<attemptId>:<index>"`; el servidor identifica el segmento por esa clave.
- Un `eventId` repetido con el mismo contenido es ignorado; con contenido distinto se descarta el
  segundo (el estado terminal existente prevalece).
- El estado local se reconcilia con la respuesta del servidor y con `GET .../:jobId`.

## Estados contradictorios

Cuando el servidor indica un estado terminal distinto al local (`updateJobFromServerStatus`), gana el
servidor; el dispositivo registra un evento local informativo y no reintenta el envío.
