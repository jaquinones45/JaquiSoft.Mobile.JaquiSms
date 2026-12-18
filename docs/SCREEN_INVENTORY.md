# Screen Inventory (Fase 09)

> **Actualizado en fase 10.5.** El inventario de la UI principal cambió; ver
> [SIMPLIFIED_UI.md](SIMPLIFIED_UI.md) y [NAVIGATION_REDESIGN.md](NAVIGATION_REDESIGN.md).
> `DashboardScreen` y el onboarding pre-login fueron eliminados; el resto de pantallas
> se conserva en rutas secundarias.

Verificado en fase 09: **36 archivos** contienen pantallas Compose
(`grep -rl "fun .*Screen("` en `features/`). La tabla agrupa por flujo; las
filas 3 (auth) y 25 (cuenta) representan varios archivos cada una.

| # | Pantalla | Archivo | Ruta | Datos |
|---|---|---|---|---|
| 1 | Splash | features/splash/SplashScreen.kt | — | sesión local |
| 2 | Onboarding (7 pasos) | features/onboarding/OnboardingScreen.kt | — | permisos, SIM |
| 3 | Login / Registro / Recuperación / Verificación | features/auth/*.kt | — | auth API |
| 4 | Sesión expirada | features/auth/SessionExpiredScreen.kt | — | session |
| 5 | Selección de cuenta | features/accounts/AccountSelectionScreen.kt | — | cuentas |
| 6 | Dashboard | features/dashboard/DashboardScreen.kt | `home` | summary, usage, devices, activity, features + Room |
| 7 | Consumo | features/usage/UsageScreen.kt | `usage` | usage/* |
| 8 | Historial | features/history/HistoryScreen.kt | `history` | dashboard/messages + Room |
| 9 | Detalle de mensaje | features/history/MessageDetailScreen.kt | `message/{id}` | message, events + Room |
| 10 | Pendientes | features/pending/PendingScreen.kt | `pending_messages` | dashboard/messages (PENDING) |
| 11 | Integraciones | features/integrations/IntegrationsScreen.kt | `integrations` | api-keys |
| 12 | Asistente de API Key | features/integrations/ApiKeyWizardScreen.kt | `api_key_wizard` | devices + api-keys |
| 13 | Clave creada (one-shot) | features/integrations/ApiKeyCreatedScreen.kt | `api_key_created` | secreto efímero |
| 14 | Detalle de API Key | features/integrations/ApiKeyDetailScreen.kt | `api_key_detail/{id}` | api-keys |
| 15 | Guía de integración | features/integrations/IntegrationGuideScreen.kt | `integration_guide` | estático + device |
| 16 | Dispositivos | features/devices/DevicesScreen.kt | `devices` | devices |
| 17 | Registro de dispositivo | features/devices/DeviceRegistrationScreen.kt | `device_registration` | device-auth |
| 18 | Detalle de dispositivo | features/devices/DeviceDetailScreen.kt | `device_detail/{id}` | devices |
| 19 | Gateway | features/gateway/GatewayStatusScreen.kt | `gateway_status` | WS + estado local |
| 20 | Envío local | features/sms/SendSmsScreen.kt | `send_sms` | Room |
| 21 | Envío remoto | features/remote/RemoteSmsScreen.kt | `remote_sms` | jobs |
| 22 | Consentimiento y supresiones | features/consent/ConsentScreen.kt | `consent` | /sms/recipients/* |
| 23 | Ajustes | features/settings/SettingsScreen.kt | `settings` | DataStore + features |
| 24 | Perfil | features/profile/ProfileScreen.kt | `profile` | sesión |
| 25 | Cuenta / Miembros / Invitaciones | features/accounts, Auth | `account_settings`, `members`, `invitations` | API cuenta |
| 26 | Seguridad y sesiones | features/sessions/SessionsScreens.kt | `security` | sessions |
| 27 | Auditoría | features/sessions/SessionsScreens.kt | `audit` | audit |
| 28 | Diagnóstico | features/diagnostics/DiagnosticsScreen.kt | `diagnostics` | estado local |
| 29 | Webhooks | features/webhooks/WebhooksScreen.kt | `webhooks` | `/webhooks` (solo si `WEBHOOKS_UI_ENABLED`) |
| 30 | Asistente de webhook (5 pasos) | features/webhooks/WebhookWizardScreen.kt | `webhook_wizard` (crear) · `webhook_edit/{webhookId}` (editar) | devices + api-keys + `/webhooks`, `PATCH /webhooks/{id}`, `PATCH /api-keys/{id}` |
| 31 | Secreto de webhook (one-shot) | features/webhooks/WebhookSecretScreen.kt | `webhook_secret` | memoria, sin persistencia |
| 32 | Detalle de webhook y entregas | features/webhooks/WebhookDetailScreen.kt | `webhook_detail/{webhookId}` | `/webhooks/{id}`, deliveries, attempts; acción Editar |
| 33 | Documentación de API | features/integrations/DeveloperDocsScreen.kt | `developer_docs` | estático + Swagger |
| 34 | Ejemplos de API | features/integrations/ApiExamplesScreen.kt | `api_examples` | estático |

Todas las pantallas usan el design system común; ninguna contiene datos ficticios de
producción.

Fase 09 añade a Diagnóstico la acción **Copiar diagnóstico** (texto saneado,
sin teléfonos ni tokens) y `FLAG_SECURE` a las pantallas con secretos
(login, registro, recuperación, clave API creada/detalle, secreto de webhook).