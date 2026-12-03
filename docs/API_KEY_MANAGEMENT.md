# API Key Management (Fase 07)

Administración de credenciales de integración desde `features/integrations/`.

## Asistente de creación (wizard)

Pasos confirmados en `ApiKeyWizardViewModel`:

1. Nombre, descripción y entorno (LIVE/TEST).
2. Scopes con **mínimo privilegio**: por defecto solo `integration:validate`.
3. Acceso a dispositivos (`SELECTED` por dispositivo, o todos).
4. SIMs permitidas.
5. Límites (diarios, mensuales, RPM), países y expiración.
6. Revisión y creación.

Scopes soportados: `integration:validate`, `devices:read`, `devices/status`,
`sms:send`, `sms:read`, `sms:cancel`, `usage:read`.

## Reglas de secreto

- La clave completa se muestra **una sola vez** tras crearla (`ApiKeyCreatedScreen`).
- Se puede copiar al portapapeles marcando el contenido como sensible cuando Android lo
  permite; no se promete borrado del portapapeles.
- No se persiste la clave en Room, DataStore, logs ni estado de navegación.
  (`ApiKeySecretStore` es un almacén efímero en memoria).
- No se puede volver a mostrar una clave generada ni recuperar una revocada.

## Rotación y revocación (§22)

- **Rotar**: diálogo de confirmación; la clave anterior queda inválida y se emite una nueva
  que se muestra una única vez.
- **Revocar**: diálogo destructivo con confirmación explícita; la clave deja de autenticar
  inmediatamente.
- Ambas acciones requieren permisos `API_KEYS_MANAGE` en el backend.

## `sms:cancel`

Añadido en fase 07. Permite cancelar mensajes pendientes vía
`POST /sms/{messageId}/cancel` sin conceder `sms:send`. El backend valida el scope con
`@RequireApiKeyScopes('sms:cancel')`; el DTO permite hasta 7 scopes.