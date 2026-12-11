# Navigation (Fase 08)

> **Actualizado en fase 10.5.** La navegación principal ahora es
> `Inicio | Conexión | Ajustes` y las capacidades administrativas viven en rutas
> secundarias / `Ajustes → Opciones avanzadas`. Ver
> [NAVIGATION_REDESIGN.md](NAVIGATION_REDESIGN.md). Este documento describe el
> mecanismo de rutas vigente.

Navegación tipada centralizada en `navigation/`:

- `Destinations.kt` — objeto `Routes` con todas las rutas y helpers de argumentos.
- `JaquiSmsNavHost.kt` — grafo Compose (`NavHost`).
- `BottomBar.kt` — barra inferior con 4 secciones: Inicio, Historial, Integraciones, Ajustes.

## Rutas

| Ruta | Pantalla | Argumentos |
|---|---|---|
| `home` | DashboardScreen | — |
| `history` | HistoryScreen | — |
| `message/{messageId}` | MessageDetailScreen | `messageId` (URL-encoded) |
| `integrations` | IntegrationsScreen | — |
| `api_key_wizard?deviceId={deviceId}` | ApiKeyWizardScreen | `deviceId` opcional |
| `api_key_created` | ApiKeyCreatedScreen | — |
| `api_key_detail/{apiKeyId}` | ApiKeyDetailScreen | `apiKeyId` |
| `integration_guide` | IntegrationGuideScreen | — |
| `settings` | SettingsScreen | — |
| `usage` | UsageScreen | — |
| `pending_messages` | PendingScreen | — |
| `consent` | ConsentScreen | — |
| `send_sms` | SendSmsScreen | — |
| `diagnostics` | DiagnosticsScreen | — |
| `profile` / `account_settings` / `members` / `invitations` | pantallas de cuenta | — |
| `security` / `audit` | sesiones y auditoría | — |
| `devices` / `device_registration` / `device_detail/{deviceId}` | administración de dispositivos | `deviceId` |
| `gateway_status` | GatewayStatusScreen | — |
| `remote_sms` / `remote_sms_detail/{jobId}` | envío remoto | `jobId` |
| `webhooks` | WebhooksScreen | — |
| `webhook_wizard` | WebhookWizardScreen | — |
| `webhook_secret` | WebhookSecretScreen | — (el secreto no viaja por navegación) |
| `webhook_detail/{webhookId}` | WebhookDetailScreen | `webhookId` (URL-encoded) |
| `developer_docs` | DeveloperDocsScreen | — |
| `api_examples` | ApiExamplesScreen | — |

## Reglas

1. Los argumentos de ruta se codifican con `Uri.encode` mediante los helpers
   (`Routes.messageDetail`, `Routes.deviceDetail`, …).
2. Las pantallas de detalle reciben `onBack = { navController.popBackStack() }`.
3. Los mensajes del servidor navegan a `message/{messageId}`; los locales usan el mismo
   detalle con su id de Room.
4. La barra inferior solo muestra las rutas de `bottomBarRoutes`; las pantallas de
   administración se abren desde Ajustes o desde sus propias secciones.
5. No se guardan claves ni secretos como argumentos de navegación. El secreto de webhook se
   entrega en memoria (`WebhookSecretStore`) y la ruta `webhook_secret` no lleva argumentos.
6. La ruta `webhooks` solo se alcanza desde Integraciones si `WEBHOOKS_UI_ENABLED` está
   activa; el backend sigue autorizando cada operación.