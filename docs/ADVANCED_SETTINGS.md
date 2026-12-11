# Advanced settings (Fase 10.5)

`Ajustes → Opciones avanzadas` agrupa las capacidades técnicas que antes competían
con la tarea principal. No es un segundo dashboard: es una lista de accesos y ajustes
operativos.

## Acceso y herramientas

- Integraciones (API Keys, rotación, revocación, scopes).
- Prueba de SMS (siempre con confirmación de destinatario y aviso de costo).
- Dispositivos, estado técnico del gateway.
- SMS remoto (si la bandera `REMOTE_SMS_ENABLED` lo permite).
- Webhooks (solo si `WEBHOOKS_UI_ENABLED`).
- Documentación API (solo si `PUBLIC_API_DOCS_ENABLED`).
- Cuenta, miembros e invitaciones (según rol/permisos).
- Seguridad de la cuenta.

## Consumo

- Consumo y uso, pendientes, consentimiento y exclusión.

## Banderas y motor

- Banderas del backend en modo lectura.
- Motor SMS habilitado/pausado.
- SIM por defecto y permisos (con recuperación).
- Límites diarios/mensuales, segmentos máximos, confirmación de envío manual,
  retención de historial.
- URL base de la API.

## Acerca de / soporte

- Versión y Android, búsqueda de actualizaciones.
- Borrar historial local.
- Diagnósticos.

## Banderas de funcionalidad

Las banderas existentes se reutilizan tal cual:

- `REMOTE_SMS_ENABLED`
- `ADVANCED_USAGE_ENABLED`
- `MULTI_DEVICE_ENABLED`
- `ACCOUNT_MEMBERS_ENABLED`
- `BIOMETRIC_SECURITY_ENABLED`
- `WEBHOOKS_UI_ENABLED`
- `PUBLIC_API_DOCS_ENABLED`

No se añadieron banderas nuevas: la UI simplificada es ahora la única UI y las banderas
solo ocultan accesos, nunca desactivan seguridad, límites ni permisos.
