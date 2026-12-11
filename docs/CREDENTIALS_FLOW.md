# Credentials flow (Fase 10.5)

## Credencial principal

La pestaña **Conexión** es el punto único para obtener lo que JaquiLead necesita:

| Dato | Origen | Visible |
| --- | --- | --- |
| API Base URL | `AppSettings.apiBaseUrl` | Sí (copiable) |
| Device ID | Backend, generado al registrar el dispositivo | Sí (copiable) |
| SIM ID | `DeviceSummary.defaultSim` (backend) | Sí (copiable, si existe) |
| API Key | `ApiKeyRepository` enmascarada | Sí, enmascarada |
| Secreto completo | Solo al crear/rotar (`IssuedApiKey`) | Una vez, en `ApiKeySecretStore` |

- La clave primaria es la primera `ACTIVE` asociada al dispositivo seleccionado;
  si no hay, se muestra "Aún no hay una credencial activa".
- **Reemplazar** rota la clave seleccionada (requiere confirmación) y lleva a la pantalla
  de secreto una sola vez. Nunca se recupera una clave existente.
- **Crear otra clave** abre el asistente existente restringido al dispositivo.
- **Gestionar credenciales** abre Integraciones, donde viven todas las claves, pausas,
  revocaciones, scopes y auditoría por clave.
- Los secretos nunca se re-muestran; no hay endpoint de recuperación.
- Ninguna credencial se revoca o elimina automáticamente desde Conexión.

## Wizard de onboarding (paso 3)

- Un solo campo: **Nombre de la conexión** (sugerido `JaquiLead`).
- Petición `CreateApiKeyRequest`:
  - `environment = LIVE`
  - `scopes = integration:validate, devices:read, sms:send`
  - `deviceAccessMode = SELECTED`, `allowedDeviceIds = [deviceId]`
  - Sin webhooks, IPs, límites especiales ni expiración en el flujo simple.
- Resultado: API Key, Device ID y JSON copiable
  `{"provider":"jaquisms","baseUrl":"…/api/v1","apiKey":"…","deviceId":"…"}`.
- Advertencia de secreto único; sin copia automática.
- Los límites operativos del backend (cuotas, scopes, suspensión) siguen aplicando.

## Opciones avanzadas

URL de API, scopes, webhooks/secreto, rotación, restricciones por dispositivo/SIM,
expiración, límites por día/mes, IPs permitidas, ambiente TEST e historial de uso
permanecen disponibles en Integraciones y Ajustes → Opciones avanzadas.
