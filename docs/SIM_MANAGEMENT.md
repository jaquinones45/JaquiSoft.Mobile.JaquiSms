# SIM Management (Fase 07)

La app administra SIMs locales y remotas con datos reales del sistema
(`core/permissions/SimProvider`).

## Local

- `SettingsScreen` y `DiagnosticsScreen` muestran las SIMs detectadas
  (`subscriptions()`), la SIM seleccionada y su estado.
- La selección por defecto se persiste en Room (`selectedSubscriptionId`).
- Si la SIM configurada desaparece, se marca `simMissing` y la UI pide re-seleccionar.

## Remota

- El detalle de dispositivo lista las SIMs reportadas por el gateway.
- El asistente de API Keys permite restringir `allowedSimIds` por credencial.
- `GET /usage/by-sim` entrega el consumo por SIM en el período consultado.
- `GET /dashboard/devices` reporta `todayAccepted` y `todaySegments` por dispositivo/SIM.

## Reglas

1. No se leen SMS personales ni se accede a SIMs sin `READ_PHONE_STATE`.
2. Dual SIM: cada SIM se identifica por `subscriptionId`; nunca se asume la SIM 1.
3. Los filtros de historial aceptan `simId` y se combinan con estado, búsqueda y rango.
4. No se inventan datos de operador: si el sistema no lo expone, se muestra desconocido.