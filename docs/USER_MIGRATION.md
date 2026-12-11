# User migration (Fase 10.5)

## Datos existentes

| Dato | Almacenamiento | Cambio |
| --- | --- | --- |
| Sesión de usuario (JWT/refresh) | `SecureTokenStorage` (Keystore) | Sin cambios |
| Cuenta activa y dispositivos | Backend + `DeviceSessionManager` | Sin cambios |
| SIM seleccionada, tema, idioma, límites, retención, URL API | Room `gateway_settings` | Sin cambios |
| Historial de mensajes | Room | Sin cambios |
| API Keys | Backend (hash) | Sin cambios; no se fuerza rotación |
| Gateway (manualEnabled, configuración) | Room + `GatewayManager` | Sin cambios |
| Trabajos pendientes / eventos | Room + WorkManager | Sin cambios |

## ¿Qué ve un usuario existente al actualizar?

- `onboardingCompleted` ya era `true` (lo marcaba el antiguo onboarding pre-login),
  por lo que **no** se muestra el nuevo asistente.
- La app abre en **Inicio** con la nueva presentación; la sesión, el dispositivo, la SIM,
  la API Key y el historial se conservan.
- Las rutas antiguas siguen existiendo: ningún enlace funcional se rompe.

## ¿Qué ve un usuario nuevo?

- Login/Registro directo (sin pantallas promocionales).
- Asistente de 3 pasos (permisos, dispositivo, credencial) o "Configurar después".
- `onboardingCompleted` pasa a `true` al finalizar u omitir.

## Base de datos

No se modificó el esquema Room (v5). No se eliminaron tablas, columnas ni preferencias.
No se requiere migración destructiva ni reinstalación.

## Reinstalación / nuevo teléfono

- `onboardingCompleted` vuelve a `false`: se muestra el asistente.
- El registro de dispositivo es idempotente por `installationId`; un dispositivo ya
  asociado a la cuenta se detecta y se reutiliza su vínculo cuando el backend lo permite.
- Una API Key existente sigue siendo válida; el asistente puede omitirse desde Conexión.

## Seguridad

JWT, refresh tokens, Keystore, aislamiento por cuenta, tokens de dispositivo, hashing de
API Keys, scopes, idempotencia, límites de envío, consentimiento, supresión de
destinatarios, protección de webhooks, auditoría y persistencia duradera de mensajes
no fueron alterados.
