# Guía de integración (en la app)

La guía vive en **Integraciones → Guía de integración** (`IntegrationGuideScreen`)
y muestra datos reales de la cuenta y del dispositivo seleccionado.

## Pasos mostrados

1. **Registrar el dispositivo**: URL de la API (`…/api/v1`) y Device ID copiables.
2. **Validar la conexión**: `curl` a `POST /api/v1/integrations/validate` con
   `X-API-Key` y `{"deviceId":"..."}`.
3. **Usarla en la aplicación**: ejemplos JavaScript/TypeScript y Python con la
   misma llamada, tomando la clave de una variable de entorno del servidor.

Además: sección de seguridad (clave solo en servidor, nunca en apps móviles ni
repositorios; TEST nunca envía SMS) y aviso de que el envío remoto requiere el gateway
del dispositivo activo y la autorización remota local habilitada (fase 06).

## Reglas de presentación

- La clave **no** se muestra en la guía; se usa el marcador `<API_KEY>`.
- No se genera ni copia ningún secreto desde aquí.
- `POST /sms/send` se documenta con `Idempotency-Key` y el error `SMS_REMOTE_DISABLED`
  cuando el motor está apagado; no se promete entrega.
- La URL sale de la configuración de la app (`AuthApiProvider.resolveBaseUrl`), no
  de un valor inventado.

## Código de referencia

```bash
curl -X POST "$BASE_URL/integrations/validate" \
  -H "X-API-Key: $JAQUISMS_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{"deviceId":"jqs_dev_..."}'
```

Para el envío real, la integración debe usar `POST /sms/send` con `Idempotency-Key` y manejar
`SMS_REMOTE_DISABLED` cuando el motor esté apagado; el estado se consulta por
`GET /sms/{messageId}` y los webhooks firmados están disponibles desde la fase 08 (ver
`WEBHOOK_MANAGEMENT.md`).
