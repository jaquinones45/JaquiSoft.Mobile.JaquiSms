# Onboarding flow (Fase 10.5)

## Secuencia

```text
Splash (logo + indicador discreto, sin textos promocionales)
  → Sesión guardada válida → Inicio
  → Sin sesión → Login / Registro (Google/GitHub si el backend los expone)
  → Cuenta validada → ¿onboardingCompleted?
        sí  → Inicio
        no  → SetupWizard (máximo 3 pasos)
               1. Permisos
               2. Dispositivo
               3. Credencial
               → Resultado "¡Todo listo!" → Inicio
```

## Reglas

- Splash solo mientras `AuthState.Initializing` valida el refresh token; sin
  esperas artificiales ni pantallas promocionales previas al login.
- No hay onboarding informativo antes del login.
- El wizard se muestra una vez por instalación/cuenta (persistido en
  `AppSettings.onboardingCompleted`, Room). Si el usuario elige
  "Configurar después", se marca completado y la app muestra "Configuración
  pendiente" en Inicio con acceso directo a Dispositivos.
- Cada paso reutiliza servicios existentes: `SmsPermissionManager`, `SimProvider`,
  `DeviceRegistrationRepository` (idempotente por installationId, Device ID generado
  por el backend), `ApiKeyRepository` y `ApiKeySecretStore`.
- "Paso X de 3" solo aplica a los pasos 1–3; la pantalla de resultado no cuenta como
  paso adicional.
- El registro del dispositivo y la creación de la credencial son acciones explícitas
  del usuario; nunca se envían SMS ni se activa el gateway durante el onboarding.
- Los datos técnicos (modelo, versión de Android, versión de app, installation ID,
  capacidades, SIMs) se envían automáticamente dentro del registro; el usuario solo
  confirma el nombre del dispositivo y, si aplica, la SIM.
- La credencial se crea restringida al dispositivo registrado y con scopes mínimos
  (`integration:validate`, `devices:read`, `sms:send`).
- El secreto completo se muestra una sola vez, vive en memoria (`ApiKeySecretStore`)
  y se borra al finalizar. Se puede copiar la clave o el JSON
  `{"provider":"jaquisms","baseUrl":"…/api/v1","apiKey":"…","deviceId":"…"}`.
- `SecureWindowEffect` bloquea capturas mientras se muestra el secreto.

## Recuperación

- Permiso revocado: Inicio muestra "Permisos pendientes" y una acción para conceder
  o abrir ajustes; no reinicia el onboarding.
- SIM cambiada o retirada: Inicio muestra "SIM no disponible" y permite elegir SIM.
- Dispositivo revocado: estado "Dispositivo revocado", sin acción de reactivación.
- Sesión expirada: flujo de sesión existente; al volver, el progreso persistido evita
  repetir pasos completados.
- Reinstalación: `onboardingCompleted` vuelve a `false`; el wizard detecta el enlace
  de dispositivo existente (si las credenciales de dispositivo sobreviven) o registra
  de nuevo de forma idempotente.
