# Phase 08 Report — Android (JaquiSoft.Mobile.JaquiSMS)

Fecha: 2026-11-28 · Prompt 08 (API pública, webhooks, documentación e integraciones externas).

## Alcance entregado

- **Webhooks**: lista, detalle, wizard de creación en 5 pasos (nombre/URL → eventos →
  filtros → revisión → confirmación), revelado del secreto de firma de una sola vez,
  historial de entregas con intentos, reintento manual y rotación de secreto con
  confirmación. Acceso desde Integraciones solo con `WEBHOOKS_UI_ENABLED` activa.
- **Secreto de firma**: `WebhookSecretStore` en memoria, sin persistencia en disco, logs,
  navegación ni `SavedStateHandle`; copia con `SecureClipboard`.
- **Entregas**: estados traducidos, código HTTP, resultado de intento y último error saneado;
  reintento manual visible solo en estados reintentables (puede responder `503
  WEBHOOK_DISABLED` si el backend deshabilita el replay).
- **Evento de prueba** con mensaje opcional; nunca envía SMS ni consume cuotas.
- **Documentación para desarrolladores**: `DeveloperDocsScreen` (URL base, tres
  credenciales, endpoints, `problem+json`, rate limit, idempotencia, webhooks, Swagger,
  sandbox) y `ApiExamplesScreen` (cURL, Node, NestJS, JS/TS, Python, PHP, C#, Java y
  verificación de firma).
- Strings nuevos en español e inglés; navegación tipada con rutas `webhooks`,
  `webhook_wizard`, `webhook_secret`, `webhook_detail/{webhookId}`, `developer_docs`,
  `api_examples`.
- Ajustes muestra la flag `WEBHOOKS_UI_ENABLED` de solo lectura (no es seguridad).

## Verificación real

| Comando | Resultado |
|---|---|
| `./gradlew compileDebugKotlin` | ✅ BUILD SUCCESSFUL |
| `./gradlew testDebugUnitTest` | ✅ 156 pruebas, 0 fallos, 0 errores (32 clases) |
| `./gradlew assembleDebug` | ✅ APK generado (`app-debug.apk`, ~21.7 MiB) |
| `./gradlew lintDebug` | ✅ 0 errores, 111 warnings |
| Pruebas instrumentadas Compose | ⏳ no ejecutadas (sin emulador) |
| Capturas de pantalla | ⏳ no disponibles (sin emulador/dispositivo) |
| UI de webhooks en dispositivo | ⏳ no verificada (sin emulador) |

Pruebas nuevas de la fase: `WebhookMappersTest`, `WebhookRepositoryTest`,
`WebhookSecretStoreTest` y `WebhookValidationTest`.

## Decisiones de diseño

- La app **no** es un SDK y nunca entrega, firma ni valida webhooks: solo muestra el contrato
  y los ejemplos.
- El secreto no viaja por argumentos de navegación; se entrega en memoria al salir de la
  creación o rotación.
- La sección se oculta si la flag está apagada; el backend autoriza igualmente cada acción.
- Los ejemplos y la documentación usan la URL base del entorno y no contienen claves reales.

## No completado en esta fase

- Verificación visual de las pantallas de webhooks en emulador/dispositivo (⏳).
- Pruebas físicas de recepción de webhooks en un servidor real (fuera de la app; requiere
  infraestructura del integrador).

## Riesgos y notas

- Si el proceso muere antes de guardar el secreto, no se puede recuperar: hay que rotarlo.
- La documentación de Swagger depende de que el entorno exponga `/api/docs`; si no, la app
  informa el fallo sin romper la navegación.
- El reintento manual depende de `WEBHOOK_REPLAY_ENABLED` en backend.