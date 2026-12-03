# Secreto de firma de webhooks (Android)

El secreto HMAC de una suscripción se emite **una sola vez**. La app lo entrega al usuario en
memoria y no lo persiste.

## Ciclo de vida

1. El backend crea el webhook (o rota el secreto) y devuelve `secret` únicamente en esa
   respuesta.
2. `WebhookWizardViewModel` / `WebhookDetailViewModel` guardan el resultado en
   `WebhookSecretStore`, un `@Singleton` que mantiene el valor **solo en memoria** mediante un
   `StateFlow`.
3. Se navega a `WebhookSecretScreen`, que muestra el secreto enmascarado con acción de copia.
4. Al salir de la pantalla (botón atrás o "Continuar") se llama a `discard()`, que limpia el
   `StateFlow`. Si se abandona sin pasar por la pantalla, el secreto se descarta igualmente al
   salir del flujo.

## Garantías

- **Nunca** se escribe en disco, `DataStore`, Room, logs, `SavedStateHandle` ni telemetría.
- La copia al portapapeles usa `SecureClipboard`, que marca el contenido como sensible cuando
  la API de Android lo permite (evita la previsualización en el portapapeles).
- La pantalla aclara que el secreto no vuelve a mostrarse y que puede rotarse si se pierde.
- Tras rotar, el secreto anterior deja de ser válido de inmediato en backend; la app no
  conserva el antiguo.

## Qué se muestra también

- Nombre y URL del webhook, eventos suscritos.
- Cabeceras que enviará el servidor: `X-JaquiSMS-Event-Id`, `X-JaquiSMS-Delivery-Id`,
  `X-JaquiSMS-Timestamp`, `X-JaquiSMS-Event-Type` y `X-JaquiSMS-Signature`.
- La fórmula de verificación (`v1=<hex>` sobre `timestamp.eventId.deliveryId.rawBody`) y la
  recomendación de verificar sobre el cuerpo crudo con tolerancia de reloj.

## Riesgos asumidos

- Si el proceso de la app muere antes de que el usuario guarde el secreto, no hay forma de
  recuperarlo: hay que rotarlo desde el detalle del webhook (acción con confirmación).
- La app no valida firmas entrantes; eso es responsabilidad del receptor del cliente.