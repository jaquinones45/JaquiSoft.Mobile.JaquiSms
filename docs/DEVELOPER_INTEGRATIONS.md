# Documentación para desarrolladores en la app

Recursos dentro de **Integraciones** que conectan a un desarrollador externo con la API
pública, sin convertir la app en un SDK ni en un portal web.

## Pantallas

| Pantalla | Archivo | Contenido |
| --- | --- | --- |
| Integraciones | `IntegrationsScreen.kt` | API Keys, webhooks (si `WEBHOOKS_UI_ENABLED`), guía y recursos |
| Guía de integración | `IntegrationGuideScreen.kt` | pasos para crear API Key, registrar dispositivo y enviar |
| Documentación de API | `DeveloperDocsScreen.kt` | URL base, autenticación, versionado, errores, rate limit, idempotencia, webhooks, Swagger y sandbox |
| Ejemplos de API | `ApiExamplesScreen.kt` | cURL, Node, NestJS, JS/TS, Python, PHP, C#, Java y verificación de firma |

## Documentación de API

- **URL base**: se muestra la del entorno configurado (`/api/v1`).
- **Autenticación**: tres credenciales separadas (JWT de usuario, `X-API-Key`, token de
  dispositivo) con la nota de que cada una tiene un alcance distinto.
- **Errores**: contrato `application/problem+json` (RFC 9457) con `code`, `detail` y
  `requestId`; los códigos públicos no revelan detalles internos.
- **Rate limiting**: cabeceras `RateLimit-*` y `Retry-After`; buckets por clave, cuenta e IP.
- **Idempotencia**: `Idempotency-Key` en envíos, con replay seguro.
- **Webhooks**: firma HMAC, reintentos y verificación sobre cuerpo crudo.
- **Swagger**: enlace a `/api/docs` (público) y `/api/docs/admin`; se abre en el navegador y
  la app informa si el entorno no expone la documentación.
- **Sandbox**: aviso de que las pruebas reales usan credenciales de entorno `TEST` y que la
  app no envía SMS reales durante pruebas automatizadas.

## Ejemplos

Cada bloque es texto seleccionable generado con la URL base del entorno; no contienen claves
reales. Incluyen la verificación de firma en Node, Python, PHP, C# y Java, y el flujo de envío
`POST /api/v1/sms/send` con `Idempotency-Key`.

## Límites deliberados

- La app **no** es un SDK: no hay librería publicada ni endpoints especiales para móvil.
- Los ejemplos son estáticos y verificables contra [PUBLIC_API.md](../../JaquiSoft.Api.JaquiSMS/docs/PUBLIC_API.md).
- No se muestran secretos, tokens ni datos de cuentas ajenas.