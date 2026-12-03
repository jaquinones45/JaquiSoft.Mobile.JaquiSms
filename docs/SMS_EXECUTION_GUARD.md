# SMS Execution Guard

Guarda de ejecución remota. Archivo: `data/engine/RemoteSmsExecutionGuard.kt`, política de ventana en
`data/engine/SendWindowPolicy.kt`.

## Orden de evaluación

| # | Condición | Motivo si falla |
|---|---|---|
| 1 | Dispositivo vinculado y autenticado | `NOT_LINKED` |
| 2 | Gateway `manualEnabled && !adminPaused` | `GATEWAY_DISABLED` |
| 3 | Gateway en estado `READY` | `NOT_READY` |
| 4 | Permiso `SEND_SMS` + telefonía disponible | `PERMISSIONS` |
| 5 | Motor local habilitado (`engineEnabled`) | `ENGINE_DISABLED` |
| 6 | Autorización local de ejecución remota | `EXECUTION_NOT_AUTHORIZED` |
| 7 | Servidor: `remoteSmsAvailable` y `gatewayEnabled` (config persistida) | `REMOTE_NOT_AVAILABLE` |
| 8 | Ventana de envío (si está activa) | `SEND_WINDOW` |
| 9 | SIM activa disponible | `NO_SIM` |

La UI muestra el primer motivo bloqueante traducido y el usuario puede corregirlo desde la pantalla de
Envíos remotos o Ajustes.

## Reglas inquebrantables

- **Una API Key no habilita el gateway.** El permiso remoto del servidor no reemplaza la autorización
  local; la ejecución remota se autoriza explícitamente en el dispositivo.
- **No se reactiva lo que el usuario detuvo manualmente.** `manualEnabled` lo controla sólo el usuario;
  ni el servidor ni un hint WS lo cambian.
- **La guarda se evalúa dos veces por trabajo**: antes de reclamar y de nuevo inmediatamente antes de
  `start`, después de `accept`. Si algo cambió (pausa, ventana, permisos), el trabajo se abandona.
- **Ventana de envío**: soporta cruce de medianoche (`22:00–06:00`); inicio igual a fin = ventana vacía.
  La hora usada es la del reloj local del dispositivo; el servidor mantiene su propia validación.

## Persistencia

La autorización de ejecución remota y la ventana viven en ajustes locales (`RemoteSmsSettingsEntity`)
y se sincronizan con la UI de ajustes; el servidor no puede activarlos por su cuenta.
