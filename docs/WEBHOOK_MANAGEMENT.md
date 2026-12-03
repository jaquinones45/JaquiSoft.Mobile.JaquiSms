# Gestión de webhooks (Android)

Pantallas del módulo `features/webhooks` para administrar suscripciones de webhook de la
cuenta. Toda la lógica sensible vive en el backend; la app solo presenta el contrato de
`/api/v1/webhooks` y nunca firma ni entrega eventos.

## Visibilidad

- La sección aparece en **Integraciones** solo cuando la feature flag efectiva
  `WEBHOOKS_UI_ENABLED` es `true`; si está deshabilitada se muestra un aviso "no disponible"
  y no se navega a la pantalla.
- La pantalla lista solo webhooks de la cuenta activa. Un rol sin permiso de gestión ve el
  mensaje "tu rol no puede administrar webhooks".
- Las feature flags no son seguridad: el backend rechaza cualquier acción no autorizada.

## Pantallas

| Pantalla | Archivo | Ruta | Datos |
| --- | --- | --- | --- |
| Lista de webhooks | `WebhooksScreen.kt` | `webhooks` | `GET /webhooks` |
| Asistente de creación (5 pasos) | `WebhookWizardScreen.kt` | `webhook_wizard` | `GET /devices`, `GET /api-keys`, `POST /webhooks` |
| Secreto one-shot | `WebhookSecretScreen.kt` | `webhook_secret` | respuesta de creación/rotación |
| Detalle | `WebhookDetailScreen.kt` | `webhook_detail/{webhookId}` | `GET /webhooks/{id}` + entregas |
| Detalle de entrega | diálogo en `WebhookDetailScreen.kt` | — | `GET /webhooks/deliveries/{id}` + intentos |

## Asistente de creación

1. **Nombre y URL** — nombre de 1 a 80 caracteres y URL HTTPS pública. El hint aclara que el
   servidor rechaza direcciones locales/privadas, redirecciones y puertos no permitidos
   (protección SSRF, aplicada en backend).
2. **Eventos** — entre 1 y 20 eventos de los 17 disponibles; se recomiendan
   `sms.delivered`, `sms.failed` y `sms.unknown`.
3. **Filtros** (opcional) — dispositivos y API Keys de la cuenta; sin filtros el webhook
   recibe todos los eventos de la cuenta.
4. **Revisión** — resumen de nombre, URL, eventos y filtros.
5. **Confirmación** — se informa que el secreto de firma se muestra **una sola vez**.

La validación local es de forma (nombre, URL, al menos un evento); la autoridad final es el
backend, que devuelve `problem+json` ante cualquier rechazo.

## Acciones del detalle

- **Enviar evento de prueba** (`webhook.test`) con mensaje opcional. Nunca envía SMS ni
  afecta el consumo.
- **Pausar / Reanudar** — un webhook pausado no recibe entregas nuevas; las pendientes se
  cancelan en backend.
- **Rotar secreto** con confirmación explícita: el secreto anterior deja de ser válido de
  inmediato y el nuevo se muestra una sola vez.
- **Eliminar** con confirmación: las entregas pendientes se detienen y el historial deja de
  estar disponible.
- **Ver entregas** y abrir el detalle de cada una (ver [WEBHOOK_DELIVERIES.md](WEBHOOK_DELIVERIES.md)).

## Errores y estados

- Lista vacía con `EmptyState` y acceso directo a crear el primer webhook.
- Errores de red usan el mismo patrón de reintento que el resto de la app.
- Las fechas se muestran en el formato del design system; los estados usan etiquetas
  traducidas es/en.
- Nunca se registran URLs con credenciales ni secretos en logs de la app.