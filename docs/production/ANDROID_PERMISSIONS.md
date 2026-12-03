# Permisos Android y privacidad

| Permiso | Uso | Cuándo se pide | Si se deniega |
|---|---|---|---|
| `SEND_SMS` | Enviar SMS ordenados por la integración | Al activar el motor/gateway | El gateway no opera |
| `READ_PHONE_STATE` | Detectar SIM y estado de telefonía | Al configurar gateway | Sin datos de SIM |
| `READ_PHONE_NUMBERS` (si aplica) | Identificar línea de la SIM | Al configurar gateway | SIM con datos limitados |
| `POST_NOTIFICATIONS` (13+) | Notificación del gateway | Al activar gateway | Servicio sin notificación visible (riesgo) |
| `INTERNET` / `ACCESS_NETWORK_STATE` | API y WebSocket | Instalación | No funciona |
| `RECEIVE_BOOT_COMPLETED` | Declarado pero receptor deshabilitado | — | Sin efecto por diseño |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Abrir diálogo de batería | Acción del usuario | Gateway puede suspenderse |

## Lo que la app NO hace

- No lee SMS personales (`READ_SMS` no se usa para bandeja).
- No intercepta SMS entrantes de otros fines.
- No solicita acceso a contactos, ubicación, cámara ni micrófono.
- No usa accesibilidad ni permisos privilegiados.
- No busca evadir límites de Android ni del operador.

## Datos que viajan al backend

- Metadatos de mensajes ordenados por la integración (número destino,
  contenido cifrado en tránsito, estado, segmentos).
- Identificadores de dispositivo y SIM enmascarada.
- Estado de gateway y diagnóstico saneado (sin contenido ni teléfonos).
- Nunca contraseñas, tokens ni el contenido de SMS personales.

## Almacenamiento local

- Tokens en almacenamiento seguro; nunca en logs.
- Base Room con mensajes/jobs propios; purga según retención.
- Sin backup (`allowBackup=false`) y reglas de extracción restrictivas.

## Transparencia

La app explica en onboarding cada permiso y su propósito. El usuario puede
revocar permisos en cualquier momento; el diagnóstico muestra el estado real y
qué función queda limitada.

## Cumplimiento

La app declara el uso de SMS en la ficha de Play (si se publica) y respeta las
políticas de contenido y permisos sensibles.