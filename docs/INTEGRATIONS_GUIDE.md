# Integrations Guide (Fase 07)

`features/integrations/IntegrationGuideScreen.kt` — guía de integración dentro de la app.

## Contenido

1. Registrar el dispositivo y obtener `API URL` + `Device ID` (se muestran valores reales
   cuando están disponibles).
2. Validar la conexión con `POST /integrations/validate` enviando `X-API-Key`.
3. Ejemplos multi-lenguaje contra el mismo endpoint:
   - cURL
   - JavaScript / TypeScript (fetch)
   - TypeScript tipado
   - Node.js (axios)
   - NestJS (`HttpService`)
   - Python (requests)
   - PHP (cURL)
   - C# (`HttpClient`)
4. Envío y cancelación:
   - `POST /sms/send` con `Idempotency-Key` y scope `sms:send`.
   - `POST /sms/{messageId}/cancel` con scope `sms:cancel`.
5. Seguridad: la clave vive en el servidor del integrador, nunca en apps móviles ni
   repositorios públicos; las claves TEST no envían SMS reales.

## Reglas

- Todos los ejemplos usan el mismo contrato real del backend (sin endpoints ficticios).
- La clave nunca se incluye literalmente: se usa `<API_KEY>` o variables de entorno.
- Los bloques de código son seleccionables (`SelectionContainer`) para copiar.
- La guía enlaza a la pantalla de Webhooks, visible solo con `WEBHOOKS_UI_ENABLED` activa
  (el backend sigue autorizando cada operación).