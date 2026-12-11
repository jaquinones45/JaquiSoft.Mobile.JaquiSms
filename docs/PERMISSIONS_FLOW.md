# Permissions flow (Fase 10.5)

## Permisos solicitados

| Permiso | Uso | Cuándo |
| --- | --- | --- |
| `SEND_SMS` | Enviar los SMS que JaquiLead solicita al gateway | Paso 1 del onboarding y Ajustes → Dispositivo |
| `READ_PHONE_STATE` | Leer la SIM y el estado telefónico para enrutar el envío | Paso 1 del onboarding y Ajustes → Dispositivo |
| `POST_NOTIFICATIONS` | Notificación del Foreground Service en Android 13+ | Lo gestiona el sistema/canal; no se pide en el onboarding para no bloquear el flujo |

Nunca se solicitan `READ_SMS`, `RECEIVE_SMS`, contactos, ubicación, micrófono, cámara ni
accesibilidad.

## Comportamiento

- Se usan los diálogos oficiales de Android (`RequestMultiplePermissions`).
- El estado se calcula con `SmsPermissionManager.status(activity)`, distinguiendo
  `GRANTED`, `DENIED`, `PERMANENTLY_DENIED`, `NOT_REQUIRED`, `UNAVAILABLE`.
- Si el permiso fue denegado permanentemente, la acción es "Abrir ajustes de la app"
  (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`), no un diálogo que el sistema ignorará.
- Si el dispositivo no tiene telefonía (`FEATURE_TELEPHONY`), se informa y se permite
  continuar; Inicio mostrará "Servicio no disponible" en lugar de simular un gateway activo.
- Inicio refleja el estado como "Permisos pendientes" con una única acción de corrección.
- Ajustes → Dispositivo permite revisar el estado y volver a solicitar sin reiniciar el
  onboarding.

## Privacidad

El contenido de los SMS personales nunca se lee. El número de la SIM se reporta
enmascarado (últimos dígitos) mediante `DeviceContextManager`/`SimReportRequest`.
