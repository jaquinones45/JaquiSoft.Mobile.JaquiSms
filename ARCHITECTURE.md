# Arquitectura — JaquiSoft.Mobile.JaquiSMS

## Capas

```text
features/  (Compose + ViewModel, MVVM: auth, accounts, devices, integrations, sms, …)
   │
data/      (repositorios, mappers, DTOs, motor SMS)
   │
domain/    (modelos, SmsGateway)
   │
core/      (auth, deviceauth, gateway, network/auth + deviceauth, websocket, database,
            security, permissions, designsystem, di)
```

- **Clean Architecture pragmática**: interfaces y modelos de dominio para SMS; repositorios concretos con Room/Retrofit. Sin modularización multi-Gradle en el MVP.
- **MVVM**: cada pantalla tiene ViewModel con `StateFlow`; la UI observa con `collectAsStateWithLifecycle`.
- **Presentación simplificada (fase 10.5)**: `features/home`, `features/connection`,
  `features/settings` y `features/onboarding` forman la experiencia principal. Inicio reutiliza
  `DashboardViewModel` y traduce estados con `HomeGatewayPresentation`; Conexión usa
  `ConnectionViewModel`; el onboarding usa `SetupWizardViewModel`. Los estados técnicos
  permanecen en `core/gateway`; la UI solo expone estados amigables.
- **Hilt**: `AppModule` provee Json, OkHttp, Room, DAOs, dispatcher IO, URL base, token de diagnóstico, ruta WS y `SmsGateway → AndroidSmsGateway`.

## Autenticación y multitenencia

- `SessionManager` es la única fuente de verdad (`StateFlow<AuthState>`): `Initializing`,
  `Unauthenticated`, `EmailVerificationRequired`, `Authenticated`, `AccountSelectionRequired`,
  `SessionExpired`. El access token vive en memoria; refresh token y snapshot de sesión se
  cifran con Android Keystore (`SecureTokenStorage` → `SecureSecretStore` AES/GCM).
- `AuthRepository` orquesta bootstrap, login, registro, verificación, recuperación, perfil,
  sesiones, invitaciones y cuentas; `AccountRepository` cubre cuentas, miembros, invitaciones
  y auditoría.
- `AuthInterceptor` añade `Authorization: Bearer` y `X-Account-Id` (solo en rutas de cuenta);
  `TokenAuthenticator` hace refresh single-flight en 401 (un reintento, sin bucles, sin logout
  por errores transitorios).
- `AccountContextManager` expone cuenta activa y permisos a la UI; el servidor revalida
  siempre membresía y permisos.

## Dispositivos e integraciones (fase 04)

- `DeviceSessionManager` gestiona las credenciales del teléfono: access en memoria y refresh
  cifrado con Keystore bajo `device:<accountId>:*`; refresh single-flight propio
  (`DeviceRefreshService`), enlace del dispositivo de la cuenta activa y `clearAll()` al
  cerrar sesión. `DeviceAuthInterceptor`/`DeviceTokenAuthenticator` van en un cliente HTTP
  separado del de usuario.
- `DeviceContextManager` expone el vínculo local (Device ID, cuenta, estado); revocar el
  dispositivo lo limpia localmente.
- `DeviceRepository` y `ApiKeyRepository` cubren registro, listado, detalle, ajustes,
  credenciales, API Keys y actividad, con `ApiResult`/`AppErrorCode`.
- `ApiKeySecretStore` mantiene en memoria el secreto de la clave recién creada/rotada y lo
  borra al salir; `ApiKeyCreatedScreen` usa `FLAG_SECURE` y copia manual sensible.
- Pantallas: `features/devices` (registro, lista, detalle, ajustes), `features/integrations`
  (lista de claves, wizard, clave generada, detalle, guía) y dashboard con estados separados
  de registro local, motor SMS y gateway remoto.

## Gateway de dispositivo (fase 05)

- `core/gateway/GatewayManager` es la pieza central: valida vínculo y `SEND_SMS`, mantiene
  `GatewayRuntimeState` (intención manual, pausa administrativa, estado, connectionId, errores
  y marcas de tiempo) y expone un `StateFlow`. Persiste en Room y registra eventos de ciclo.
- `DeviceGatewaySocket` envuelve OkHttp WebSocket: token de dispositivo en
  `Authorization: Bearer`, sin credenciales en la URL, derivación `https→wss`, y cierre
  controlado por generación para ignorar callbacks obsoletos.
- `GatewayProtocol` replica el sobre v1, allow-lists y códigos de cierre del backend;
  `GatewayBackoff` calcula el retardo exponencial con jitter (1 s…60 s).
- Estados: `IDLE`, `WAITING_LINK`, `PERMISSION_REQUIRED`, `NETWORK_UNAVAILABLE`, `CONNECTING`,
  `AUTHENTICATING`, `HANDSHAKING`, `CONNECTED`, `READY`, `DEGRADED`, `RECONNECTING`,
  `STOPPING`, `STOPPED`, `REVOKED`, `ERROR`.
- `GatewayService` (Foreground Service `dataSync`) mantiene el proceso visible y actualiza la
  notificación; `START_NOT_STICKY` y parada manual explícita. `GatewayRecoveryWorker` solo
  intenta arrancarlo si el usuario lo activó, no está pausado y hay red.
- Heartbeat de aplicación según intervalo del servidor, reintento inmediato al recuperar red
  (`NetworkCallback`) y refresh single-flight del token de dispositivo ante `4401`.
- Pantallas: `features/gateway` (estado, eventos, comandos, diagnóstico) e interruptor en
  dashboard y ajustes; Integraciones añade prueba de conexión real.

## Envío remoto de SMS (fase 06)

- **Procesador**: `data/engine/RemoteSmsJobManager` orquesta guarda → refresh de config del
  servidor → sync → claim → accept → start → envío → callbacks → sync, serializado con `Mutex`.
- **Guarda**: `RemoteSmsExecutionGuard` evalúa nueve condiciones en orden (vínculo, gateway
  manual, READY, permisos, motor local, autorización remota, disponibilidad del servidor,
  ventana de envío y SIM) y se repite antes de `start`. Una API Key o el servidor nunca
  habilitan el gateway sin autorización local.
- **Transporte**: `RemoteSmsApi` sobre el cliente de dispositivo (`device/me/sms/jobs/*`);
  `RemoteSmsRepository` persiste trabajos, intentos, segmentos y un outbox de resultados
  (≤ 50 por lote, backoff acotado a 15 min, deduplicación por `eventId`).
- **Envío**: `SmsGateway.submitRemote` con segmentos pre-persistidos y códigos de callback
  únicos; `RemoteSmsSendReceiver` traduce callbacks SENT/DELIVERED a estados y notificaciones.
  Ambigüedad o interrupción ⇒ `UNKNOWN`, sin reenvío automático ni botón de reenvío.
- **Recuperación y disparadores**: `RemoteSmsSyncWorker` (Hilt) con arranque, ciclo periódico
  de 15 minutos, `onWelcome` del gateway y hints WS (`RemoteSmsHintHandler`); al entrar, reservas
  vencidas y segmentos antiguos se cierran como `EXPIRED`/`UNKNOWN`.
- **Selección de SIM**: `simId` solicitado → SIM por defecto del servidor → selección del
  usuario → SIM por defecto → única SIM activa; sin coincidencia se rechaza el trabajo (sin
  sustitución arbitraria).
- **UI**: `features/remote` (estado y motivo de bloqueo, autorización, ventana horaria, máximo
  de segmentos, eventos pendientes, prueba con advertencia explícita e historial) y detalle con
  destinatario enmascarado, partes y eventos. Ruta `remote_sms` desde Ajustes y
  `remote_sms_detail/{jobId}`.
- Detalle: `docs/SMS_JOB_PROCESSOR.md`, `SMS_EXECUTION_GUARD.md`, `SMS_CALLBACKS_AND_SYNC.md`,
  `SMS_MULTIPART_AND_SIM.md`, `REMOTE_SMS_UI.md`, `SMS_PHYSICAL_TEST_PLAN.md`.

## Navegación

`MainActivity` (AppCompatActivity por el soporte de locales) monta `JaquiSmsTheme` y decide el
grafo según `AuthState`: `SplashScreen`, `AuthNavHost` (onboarding, login, registro, recuperación),
`EmailVerificationScreen`, `AccountSelectionScreen`, `AuthenticatedApp` o `SessionExpiredScreen`.
Al cerrar sesión el grafo autenticado sale del back stack.

Rutas autenticadas: `home`, `history`, `integrations`, `settings`, `send_sms`, `diagnostics`,
`profile`, `account_settings`, `members`, `invitations`, `security`, `audit`, `message/{id}`,
`devices`, `device_registration`, `device_detail/{deviceId}`, `api_key_wizard?deviceId=`,
`api_key_created`, `api_key_detail/{apiKeyId}`, `integration_guide`, `gateway_status`,
`remote_sms`, `remote_sms_detail/{jobId}`.
Bottom nav: Inicio · Historial · Integraciones · Ajustes.

## Servicio de SMS

```kotlin
interface SmsGateway { suspend fun send(request: SmsRequest): SmsResult }
```

- **AndroidSmsGateway**: comprueba `SEND_SMS`; elige `SmsManager` (API 31+: `createForSubscriptionId`; anterior: `getSmsManagerForSubscriptionId`); divide el mensaje multiparte; crea `PendingIntent` únicos (`FLAG_IMMUTABLE`) por parte para SENT y DELIVERED; usa `sendMultipartTextMessage` o `sendTextMessage`.
- **FakeSmsGateway**: solo pruebas/entornos controlados; nunca toca la radio.
- `SmsResult.Accepted` significa **entregado a la radio**, no enviado ni entregado. El estado real llega por `SmsSendReceiver` (BroadcastReceiver no exportado) que actualiza Room mediante `SmsRepository`.
- Estados persistidos: `PENDING → SENDING → SENT → DELIVERED`, con `FAILED` y `UNKNOWN` (incertidumbre de entrega). No hay reintento automático.

## Persistencia local

Room (`JaquiSmsDatabase`, versión 5):

- `sms_messages`: id, externalReference, idempotencyKey, source, phoneNumber, message,
  subscriptionId, encoding, segmentCount, characterCount, status, **ownerScope**, timestamps,
  errorCode, errorMessage, attemptCount. Índices por status, createdAt, subscriptionId,
  idempotencyKey (único) y ownerScope.
- `sms_message_parts`, `sms_events`, `sms_processing_jobs`: segmentos, bitácora y cola interna
  del motor (FK con CASCADE).
- `gateway_settings`: singleton con tema, idioma, URL de API, onboarding, SIM, límites,
  retención y estado del motor.
- Fase 05: `gateway_runtime_state` y `gateway_configuration` (filas únicas, sin tokens),
  `gateway_connection_events` (índice por `at`), `gateway_commands` y `gateway_diagnostics`.
  Los heartbeats no se guardan; `HistoryCleanupWorker` poda eventos y comandos con más de
  30 días.
- Fase 06: `remote_sms_jobs`, `remote_sms_attempts`, `remote_sms_segments` (índice único
  `callbackCode`) y `remote_sms_result_events` (único por `eventId`), más
  `remote_sms_settings`. `MIGRATION_4_5` solo crea tablas nuevas.

`ownerScope` aísla el historial: `LOCAL` (filas sin sesión, incluidas las previas a fase 03),
`USR:<userId>` y `ACC:<accountId>`. Ninguna migración reasigna filas; `MIGRATION_2_3` solo
añade columna e índice y `MIGRATION_3_4` crea las tablas del gateway sin tocar datos previos.
`HistoryCleanupWorker` (WorkManager + Hilt) borra mensajes de prueba con más de 14 días; el
usuario también puede borrar desde Ajustes.

## Red y WebSocket

- Retrofit + kotlinx.serialization: `GET api/v1/health`, `GET api/v1/info`. `HealthRepository` devuelve `ApiConnectivity` (alcanzable, estado, versión, error); nunca lanza excepción a la UI.
- Auth: `auth/*`, `users/me*`, `accounts/*` (cuentas, miembros, invitaciones, auditoría) con
  `ApiResult`/`AppErrorCode` tipados. `AuthApiProvider` construye el cliente con la URL de
  ajustes en cada llamada e instala `AuthInterceptor` + `TokenAuthenticator`.
- Fase 04: `devices/*`, `device-auth/*`, `device/me*` con el cliente de dispositivo
  (`DeviceAuthInterceptor` + `DeviceTokenAuthenticator`), y `api-keys/*` con el cliente de
  usuario. El cliente de dispositivo nunca usa el token de usuario ni viceversa.
- Fase 05: `device/me/*` (config, status, heartbeat, diagnostics, disconnect) sobre el
  cliente de dispositivo; `devices/:id/connection` con el cliente de usuario.
- Fase 06: `device/me/sms/jobs/*` (jobs, claim, accept, reject, start, results,
  results/sync) sobre el cliente de dispositivo y `devices/:id/sms/test` con el cliente de
  usuario (envío de prueba desde el panel).
- `GatewayWebSocketClient`: OkHttp WebSocket de **diagnóstico** con estados
  `DISCONNECTED/CONNECTING/CONNECTED/RECONNECTING/ERROR`, reconexión exponencial (1 s…30 s)
  con jitter, heartbeat cada 30 s (`connection:ping`), cierre seguro y guardas contra callbacks
  de sockets obsoletos.
- El socket de diagnóstico se conecta en `ON_START` y se desconecta en `ON_STOP` de la
  Activity (solo primer plano). El WebSocket del **gateway de dispositivo** es distinto
  (`DeviceGatewaySocket`): lo gobierna `GatewayManager`, vive mientras el usuario mantiene el
  gateway activado y se autentica con Device Token.

## Diseño

`core/designsystem` centraliza la paleta (Primary #635BFF, Success #16A34A, Warning #F59E0B, Error #DC2626), esquemas claro/oscuro, tipografía, `Spacing` y componentes (`SectionCard`, `InfoRow`, `StatusRow`, `StatusChip`, `PendingNotice`, `EmptyState`, `LoadingState`). Material 3 con tema claro/oscuro/sistema.

## Idiomas

Strings en inglés (`values/`) y español (`values-es/`). El cambio de idioma usa `AppCompatDelegate.setApplicationLocales` con `locales_config.xml`; en versiones antiguas aplica el mecanismo compatible de AppCompat.

## Pruebas

- Unitarias JVM (Robolectric + MockWebServer): validación E.164, segmentación GSM-7/UCS-2,
  FakeSmsGateway, motor y repositorios (Room in-memory), REST/WS, autenticación de usuario,
  fase 04 (`DeviceSessionManager`, `DeviceAuthInterceptor`, `DeviceMappers`,
  `ApiKeyRepository`, `ApiKeySecretStore`, wizard), fase 05 (`GatewayBackoffTest`,
  `GatewayProtocolTest`, `DeviceGatewaySocketUrlTest`, `Migration3To4Test`) y fase 06
  (`RemoteResultAggregatorTest`, `SendWindowPolicyTest`, `Migration4To5Test`,
  `RemoteSmsDaoTest`, `FakeSmsGatewayTest`). Total actual: **142/142** en 29 clases
  (fase 07 añadió `Phase07ContractsTest`).
- La verificación con Keystore real no existe en JVM: las pruebas instalan un provider de
  software equivalente (`AndroidKeyStoreTestSupport`).
- Pendientes (requieren entorno): instrumentación Compose, ejecución de las pantallas de
  fases 04–05 en emulador/dispositivo, pruebas físicas de segundo plano y envío real de SMS
  con autorización del propietario. Login/logout de la fase 03 sí se verificaron en emulador
  Pixel 7 (ver `../docs/PHASE_03_REPORT.md`).
## Fase 07 — administración y métricas

- Nuevas rutas `usage`, `pending_messages`, `consent`; pantallas nuevas en
  `features/usage`, `features/pending`, `features/consent`.
- `DashboardRepository` centraliza `/dashboard/*` y `/usage/*`; el dashboard combina datos
  remotos con diagnóstico local.
- La UI de consumo usa Canvas nativo; el costo COP es una estimación declarada
  (`BuildConfig.SEGMENT_COST_COP`).
- El historial servidor pagina por cursor y persiste filtros en `SavedStateHandle`.
- Ajustes muestra las feature flags de `/dashboard/features` sin usarlas como seguridad.
- Pruebas: fase 07 añadió `Phase07ContractsTest`; total actual **142/142** unitarias.
- Detalle en `docs/UI_ARCHITECTURE.md`, `docs/NAVIGATION.md` y `docs/PHASE_07_REPORT.md`.

## Fase 08 — webhooks y documentación para desarrolladores

- `core/network/webhooks` (`WebhookApi`, `WebhookDtos`) y `data/repository/WebhookRepository`
  cubren suscripciones, entregas, intentos, rotación, prueba y reintento.
- `features/webhooks` contiene lista, wizard de 5 pasos, detalle, secreto y `WebhookSecretStore`
  (hand-off en memoria, nunca en disco).
- `features/integrations` añade `DeveloperDocsScreen` y `ApiExamplesScreen`; la entrada a
  Webhooks solo aparece con `WEBHOOKS_UI_ENABLED`.
- Pruebas: fase 08 añadió `WebhookMappersTest`, `WebhookRepositoryTest`,
  `WebhookSecretStoreTest` y `WebhookValidationTest`; total actual **156/156** unitarias.
- Detalle en `docs/WEBHOOK_MANAGEMENT.md`, `docs/WEBHOOK_DELIVERIES.md`,
  `docs/WEBHOOK_SECRET_SECURITY.md`, `docs/DEVELOPER_INTEGRATIONS.md` y
  `docs/PHASE_08_REPORT.md`.

## Fase 09 — build de release y seguridad de pantalla

- Tres flavors (`dev`, `staging`, `prod`) con `applicationId` propio y
  `BuildConfig.API_BASE_URL`; `resValue` para versión.
- Release con R8/`shrinkResources`; reglas de ProGuard conservan DTOs y Hilt.
- `SecureWindowEffect` aplica `FLAG_SECURE` en 6 pantallas con secretos.
- `SecureClipboard` limpia el portapapeles tras copiar tokens.
- Diagnóstico genera un texto saneado sin teléfonos, tokens ni contenido y lo
  copia con el mismo mecanismo seguro.
- Network security config restrictiva; sin tráfico cleartext; sin backup.
- Sin cambios en la arquitectura de capas; los flavors solo alteran
  configuración de build.

## Fase 09.1 — autenticación social (Google / GitHub)

```
Login / Onboarding ──► AuthRepository ──► AuthApiProvider ──► Backend /auth/oauth/*
        │                    ▲
        ├─ SocialAuthController            (Credential Manager / Custom Tabs)
        │        │
        │        └─ App Link https://api.jaquisms.jaquisoft.com/auth/mobile/callback
        │              (validación host+ruta con OkHttp antes de procesar)
        └─ Ajustes → Seguridad → Métodos de acceso → AccessMethodsScreen
                                  └► PasswordSetupScreen
```

- **Sin reemplazar** el sistema existente: correo/contraseña, verificación y recuperación
  siguen intactos; los proveedores son una vía adicional de inicio de sesión y registro.
- `core/auth/SocialProvider` + `features/auth/SocialAuthController` orquestan Google
  (Credential Manager, ID token, sin WebView) y GitHub (Custom Tabs + callback por App Link).
- `core/network/auth/SocialAuthApi` y DTOs (`GoogleChallengeResponse`, `OAuthExchangeResponse`,
  `RegistrationDraft`, `LinkedProviderDto`, `LocalAccessDto`) cubren challenge, exchange,
  registro, vinculación y métodos de acceso.
- `features/security` añade `AccessMethodsViewModel`/`AccessMethodsScreens` (vincular,
  desvincular, aviso de reautenticación) y `PasswordSetupViewModel`/`PasswordSetupScreen` para
  cuentas sin contraseña local; se recarga con `ON_RESUME` tras volver de la Custom Tab.
- El callback social valida `scheme == https`, host y ruta contra
  `BuildConfig.OAUTH_ANDROID_RETURN_URL`; enlaces con host/ruta ajenos o `tx` desconocido se
  ignoran/rechazan antes de tocar la sesión.
- Los secretos OAuth viven solo en backend; el APK guarda únicamente tokens propios de
  JaquiSMS en `SecureSecretStore`.
- Pruebas: fase 09.1 añadió `SocialAuthRepositoryTest` y `SocialAuthControllerTest`; total
  actual **173/173** unitarias.
- Detalle en `docs/auth/*.md` y `docs/PHASE_09_1_REPORT.md`.

## JaquiSMS Connect (fase 10.7)

- La sección JaquiLead vive en la pestaña **Conexión** (`features/connect/` y
  `ConnectViewModel`): entrada por QR (CameraX + ZXing, permiso `CAMERA` en tiempo de
  ejecución), código manual `XXXX-XXXX`, autorización con dispositivo/SIM configurados
  (SIM cambiable), espera de aprobación, resultado y cuentas conectadas.
- Red en `core/network/connect/`; `ConnectRepository` y `ConnectMappers`; el App Link
  `https://jaquisms.jaquaisoft.com/connect?token=...` se valida por host y formato `jqc_...`
  antes de procesarse y nunca se registra ni persiste.
- Se conservan exactamente las 3 pestañas (`Inicio`, `Conexión`, `Ajustes`); sin nuevos
  mecanismos de envío SMS ni servicios en segundo plano.
- Detalle en `../docs/integrations/jaquisms-connect/`.
