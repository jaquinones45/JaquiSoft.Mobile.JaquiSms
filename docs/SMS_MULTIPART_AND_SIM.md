# SMS Multipart & SIM Selection

## Multipart

- La división usa el mismo segmentador del envío local (`SmsGateway.divideMessage`), alineado con el
  cálculo GSM-7/UCS-2 del backend (`SmsSegmentCalculator`).
- El servidor envía `parts` y `segmentKeys` en el trabajo; el dispositivo verifica que el número de
  partes coincida con su propio cálculo antes de enviar.
- Los segmentos se persisten en una transacción **antes** de llamar a `SmsManager`; si el proceso muere
  después, el trabajo se marca `UNKNOWN` y no se reenvía.
- Los códigos de callback se generan con `MAX(rowid)` para garantizar unicidad aunque haya intentos
  previos en la tabla.

## Selección de SIM (sin fallback arbitrario)

Orden de resolución, en `RemoteSmsJobManager.resolveSim`:

1. `simId` solicitado por el servidor → coincidencia por `slotIndex` entre las suscripciones locales
   activas.
2. SIM por defecto del dispositivo (`defaultSimId` del servidor) → misma coincidencia por slot.
3. Suscripción seleccionada por el usuario en ajustes (`selectedSubscriptionId`).
4. SIM por defecto para SMS del sistema.
5. Sólo si existe **una** SIM activa, se usa esa.

Si nada coincide, el trabajo se **rechaza** (`NO_SIM` / `SIM_NOT_AVAILABLE`). Nunca se envía por una SIM
distinta a la solicitada por el servidor ni se rota SIM para sortear límites.

## Dual SIM

- La pantalla de envíos remotos y el detalle muestran el `slotIndex`/SIM usados.
- Los límites diarios/mensuales del servidor son por dispositivo, no por SIM: no hay evasión por
  alternar SIM.
