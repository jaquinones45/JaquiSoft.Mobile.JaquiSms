# Informe de fase 06 — Android

**Motor de envío remoto de SMS en el dispositivo**
Fecha: 28 de noviembre de 2026 · Proyecto: `JaquiSoft.Mobile.JaquiSMS`

Leyenda: ✅ verificado aquí · ⚠️ implementado sin verificación en dispositivo · ⏳ pendiente.

## Alcance entregado

- Room v5 (`MIGRATION_4_5`): trabajos, intentos, segmentos (callback único) y eventos de
  resultado (único por `eventId`), más ajustes de envío remoto.
- `RemoteSmsJobManager`: guarda → refresh de config → sync → claim → accept → start → envío →
  callbacks → sync, serializado con `Mutex`.
- Guarda de ejecución de nueve pasos con doble evaluación (antes de reclamar y antes de `start`).
- `SmsGateway.submitRemote` con segmentos persistidos antes del envío y códigos de callback
  únicos; `RemoteSmsSendReceiver` para SENT/DELIVERED y notificaciones.
- Outbox local con `eventId`, lotes ≤ 50, backoff acotado a 15 min y descarte de errores
  permanentes.
- Recuperación: reservas vencidas, segmentos > 10 min e interrupciones ⇒ `EXPIRED`/`UNKNOWN`,
  sin reenvío automático.
- Disparadores: hint WS, `onWelcome`, Worker periódico de 15 min y botón manual.
- UI `remote_sms` y `remote_sms_detail/{jobId}` con autorización, ventana, máximo de segmentos,
  prueba con advertencia y historial; strings es/en.

## Reglas de seguridad aplicadas

- Una API Key o el servidor nunca habilitan el gateway; la autorización remota es local.
- Token de ejecución solo en memoria.
- Hints WS no autorizan ni transportan contenido.
- Sin reenvío de `UNKNOWN` ni de parciales; sin sustitución arbitraria de SIM.
- La prueba de envío advierte que es un SMS real y requiere confirmación.

## Verificación

| Check | Resultado |
|---|---|
| `testDebugUnitTest` | ✅ 138/138 (28 clases) |
| `assembleDebug` | ✅ APK 22 MB |
| `lintDebug` | ✅ sin errores |
| UI en emulador/dispositivo | ⏳ |
| Callbacks reales del operador | ⏳ |
| Dual SIM físico | ⏳ |
| Envío remoto extremo a extremo | ⏳ |

## APK

`app/build/outputs/apk/debug/app-debug.apk`

## Referencias

- `docs/SMS_JOB_PROCESSOR.md`, `SMS_EXECUTION_GUARD.md`, `SMS_CALLBACKS_AND_SYNC.md`,
  `SMS_MULTIPART_AND_SIM.md`, `REMOTE_SMS_UI.md`, `SMS_PHYSICAL_TEST_PLAN.md`.
- Informe consolidado: `../docs/PHASE_06_REPORT.md`.
