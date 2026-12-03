# Entregas de webhook (Android)

Historial de entregas visible desde el detalle de un webhook. La app es de solo lectura
salvo el **reintento manual**, y nunca entrega eventos por sí misma.

## Origen de datos

- `GET /api/v1/webhooks/{webhookId}/deliveries` con paginación por cursor
  (`items`, `pagination.nextCursor`, `pagination.hasMore`).
- `GET /api/v1/webhooks/deliveries/{deliveryId}` para el resumen de una entrega.
- `GET /api/v1/webhooks/deliveries/{deliveryId}/attempts` para el historial de intentos.

## Estados mostrados

| Estado backend | Etiqueta |
| --- | --- |
| `PENDING` | Pendiente |
| `PROCESSING` | Procesando |
| `RETRY_SCHEDULED` | Reintento programado |
| `DELIVERED` | Entregado |
| `FAILED` | Fallido |
| `CANCELLED` | Cancelado |
| `DEAD_LETTER` | Dead letter |

Cada entrega muestra evento, fecha de creación, número de intentos y último error saneado.

## Detalle de entrega

- Código HTTP de la última respuesta (si existió), resultado del intento
  (`SUCCESS`, `RETRY`, `PERMANENT_FAILURE`, `BLOCKED`) y momento de cada intento.
- Los intentos bloqueados por SSRF se muestran como `BLOCKED`; no se reintentan mientras la
  URL siga siendo rechazada.
- Nunca se muestra el cuerpo completo de la respuesta del receptor ni cabeceras con
  credenciales.

## Reintento manual

- Disponible solo para entregas en `FAILED`, `DEAD_LETTER` o `CANCELLED` (el backend decide;
  el botón se oculta en estados no reintentables).
- Requiere que el backend tenga `WEBHOOK_REPLAY_ENABLED=true`; si está deshabilitado, la API
  responde `503 WEBHOOK_DISABLED` y la app muestra el error tal cual.
- El reintento no crea eventos nuevos ni altera los contadores de SMS: reutiliza el evento
  original.

## Retención

Las entregas terminales se conservan `WEBHOOK_DELIVERY_RETENTION_DAYS` (90 días por defecto)
y los eventos 30 días; las entregas abiertas nunca se purgan. Pasada la retención, el
historial deja de estar disponible en la app.