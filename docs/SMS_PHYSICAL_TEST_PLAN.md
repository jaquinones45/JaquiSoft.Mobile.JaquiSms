# Plan de Pruebas Físicas — Envío Remoto (Pendiente)

Estado: ⏳ **No ejecutado.** Requiere dispositivo físico real con SIM de operador, backend desplegado con
Redis y `REMOTE_SMS_ENABLED=true`. Ninguna prueba automatizada envía SMS reales.

## Requisitos

- Dispositivo Android 8+ (API 26+) con dos SIM si se prueba Dual SIM.
- SIM con saldo y operador que permita SMS.
- Backend accesible por HTTPS, Redis disponible, cuenta con API Key y dispositivo vinculado.
- Aplicación externa autorizada (Postman/script con `X-Api-Key` y `X-Device-Id`).
- **Autorización explícita del usuario** antes de cualquier envío real; costo por SMS asumido por el
  usuario.

## Casos

| # | Caso | Resultado esperado |
|---|---|---|
| P-01 | Un SMS corto a número propio | Estado `DELIVERED`; callback de entrega recibido |
| P-02 | SMS multiparte (GSM-7 > 160) | Todos los segmentos `DELIVERED`; estado `DELIVERED` |
| P-03 | Caracteres UCS-2 | Codificación `UCS2`; segmentos correctos |
| P-04 | Hints WS con app en primer plano | Reclamo inmediato (< 5 s) tras `sms.jobs.available` |
| P-05 | App en segundo plano con servicio activo | El hint despierta el worker; envío sin abrir la UI |
| P-06 | Dispositivo sin conexión al crear el job | Al reconectar, hint/worker procesa y sincroniza |
| P-07 | Cancelación antes de `start` | Job `CANCELLED`; no se envía |
| P-08 | Cancelación después de `start` | Rechazo `SMS_MESSAGE_NOT_CANCELLABLE`; no se cancela (un `start` repetido da `SMS_ALREADY_STARTED`) |
| P-09 | SIM solicitada ausente | Rechazo `SIM_NOT_AVAILABLE`; no se envía por otra SIM |
| P-10 | Autorización remota desactivada | Rechazo local `LOCAL_NOT_AUTHORIZED`; hint no fuerza envío |
| P-11 | Usuario detiene el gateway | No se reclaman jobs; estado del gateway intacto |
| P-12 | Ventana de envío fuera de horario | Bloqueo `OUTSIDE_SEND_WINDOW`; se procesa al entrar a la ventana |
| P-13 | Apagado del dispositivo durante el envío | Al reiniciar, job `UNKNOWN`; sin reenvío automático |
| P-14 | Duplicado con misma `Idempotency-Key` | Un solo SMS; respuesta `duplicated: true` |
| P-15 | Límite diario excedido | `SMS_LIMIT_EXCEEDED` (429); nada se envía |
| P-16 | Destinatario suprimido | `SMS_RECIPIENT_SUPPRESSED` (422); nada se envía |
| P-17 | Dual SIM con `simId` explícito | Envío por la SIM solicitada |
| P-18 | Envío de prueba desde el panel | SMS real único; auditoría `SMS_TEST_SEND_REQUESTED` |

## Evidencia a registrar

Para cada caso: fecha/hora, dispositivo y build, operador, `messageId`, estados observados en
`GET /sms/:messageId/events`, capturas de la app y logs **sin destinatarios completos**.

## Registro

| Caso | Estado | Fecha | Evidencia |
|---|---|---|---|
| P-01 … P-18 | ⏳ pendiente | — | — |
