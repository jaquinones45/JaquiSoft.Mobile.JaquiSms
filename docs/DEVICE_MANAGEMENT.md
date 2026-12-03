# Device Management (Fase 07)

Pantallas: `features/devices/DevicesScreen.kt`, `DeviceDetailScreen.kt`,
`DeviceRegistrationScreen.kt`, `DeviceUi.kt`.

## Lista de dispositivos

- Consume `GET /devices` (cuenta activa).
- Muestra nombre, plataforma, estado (ACTIVE / PAUSED / …), gateway autorizado o pendiente,
  última vez visto y número de SIMs.
- Cada fila abre `device_detail/{deviceId}`.

## Detalle

- Datos del dispositivo, SIMs registradas, estado de presencia y comandos disponibles
  (siempre sujetos a permisos `DEVICES_VIEW` / `DEVICES_MANAGE`).
- Acciones sensibles con confirmación; el backend autoriza cada llamada.

## Registro

- `device_registration` genera credenciales de dispositivo y las guarda de forma segura
  (Keystore; ver `SECURE_TOKEN_STORAGE.md`).
- Un token de dispositivo nunca administra cuentas.

## Reglas

1. Toda consulta está filtrada por `accountId` en el backend.
2. Los estados vacíos usan `EmptyState`, no tablas ficticias.
3. El dashboard reutiliza `GET /dashboard/devices` para el resumen de hasta 500 ms de caché.
4. Esta fase no añade administración de miembros del dispositivo más allá de lo ya existente;
   no se eliminó ninguna funcionalidad previa.