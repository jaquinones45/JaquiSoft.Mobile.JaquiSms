# AGENTS.md — JaquiSoft.Mobile.JaquiSMS

Guía para agentes que trabajen en la app Android.

## Reglas no negociables

- Kotlin + Jetpack Compose + Material 3 + Hilt; sin Flutter, React Native ni Expo.
- Sin Firebase/FCM ni Google Play Services innecesarios.
- No usar servicios de accesibilidad para enviar SMS.
- No solicitar permiso para leer SMS personales (`READ_SMS`, `RECEIVE_SMS`); no leer la bandeja.
- No recopilar IMEI ni identificadores restringidos.
- No implementar mecanismos para evadir restricciones de Android u operador.
- No desactivar la validación TLS; cleartext solo en redes de desarrollo declaradas.
- No enviar SMS automáticamente al iniciar ni en pruebas.
- No reintentar un envío si existe incertidumbre (marcar `UNKNOWN`).

## Fase 10.7 — JaquiSMS Connect

- La vinculación JaquiLead vive en la pestaña **Conexión**; se mantienen exactamente 3
  pestañas (`Inicio`, `Conexión`, `Ajustes`).
- Entradas: escáner QR (CameraX + ZXing, permiso `CAMERA` solo en tiempo de ejecución), código
  manual `XXXX-XXXX` y App Link `https://jaquisms.jaquaisoft.com/connect?token=...`.
- Validar host y formato `jqc_...` en el App Link; nunca registrar ni persistir el token.
- Reutilizar el dispositivo y SIM configurados, permitiendo cambiar de SIM; sin credenciales
  nuevas en el cliente para API Key ni secretos de webhook.
- No añadir pestañas, permisos de SMS personales, IMEI, Firebase ni evasión del sistema.
- Foreground Service: solo `GatewayService` con `foregroundServiceType="dataSync"`
  justificado, notificación visible y arranque desde acción del usuario o recuperación
  permitida; no usar `START_STICKY` como garantía, ni alarmas exactas, WakeLocks permanentes
  o pedidos automáticos de exclusión de batería.
- El gateway es opt-in: sin `manualEnabled` no hay servicio; una configuración remota nunca
  reactiva un gateway detenido manualmente; `BootReceiver` permanece deshabilitado por
  defecto y no se habilita sin autorización.
- No abrir el WebSocket desde WorkManager ni encadenar trabajos para evadir límites; el token
  de dispositivo solo va en `Authorization`, nunca en query ni por el socket el refresh.
- No guardar heartbeats históricos ni tokens en Room; el historial de conexión se poda a 30
  días.
- El envío remoto exige autorización local explícita; nunca se activa solo porque el servidor
  o una API Key lo indiquen. Los hints WS no autorizan envíos.
- No persistir el token de ejecución (`accept`) en Room, prefs ni logs; vive solo en memoria.
- No añadir reenvío automático ni botón de reenvío para estados `UNKNOWN` o parciales.
- No sustituir la SIM solicitada por otra: si no está disponible, rechazar el trabajo.
- No implementar fases posteriores sin autorización.
- Tokens solo vía `SessionManager`/`SecureTokenStorage` (usuario) o
  `DeviceSessionManager`/`SecureDeviceTokenStorage` (dispositivo); access en memoria, refresh
  cifrado con Keystore. Nunca en Room, preferencias planas, logs ni backups.
- No cerrar la sesión por errores transitorios (red/5xx); solo por rechazo definitivo del refresh.
- No mezclar historial entre scopes (`LOCAL`, `USR:`, `ACC:`); no reasignar filas locales.
- Las credenciales de dispositivo se guardan por cuenta; cambiar de cuenta no transfiere el
  dispositivo y logout ejecuta `clearAll()`.
- El secreto completo de una API Key solo puede vivir en `ApiKeySecretStore` (memoria) y se
  borra al salir; nunca en Room, prefs, logs ni archivos. La copia es manual y el portapapeles
  debe marcarse como sensible en Android 13+.
- No existe recuperación de API Keys: solo rotación. La prueba de envío desde la UI advierte que
  se enviará un SMS real y siempre requiere confirmación.
- Navegación principal fija: exactamente 3 pestañas (`Inicio`, `Conexión`, `Ajustes`). No añadir
  pestañas nuevas; las capacidades operativas van en rutas secundarias o en
  `Ajustes → Opciones avanzadas`.
- Inicio nunca debe mostrar "Gateway activo" si el teléfono no puede enviar (sin permisos, sin
  SIM, sin telefonía, revocado o pausado). Usar `HomeGatewayPresentation`.
- El onboarding post-login tiene como máximo 3 pasos (permisos, dispositivo, credencial), es
  omitible/reanudable y no persiste secretos.
- No mostrar métricas técnicas (latencia, heartbeat, IDs de conexión, logs, Redis/BullMQ) en la
  UI principal.

## Comandos

```bash
export JAVA_HOME=/ruta/jdk-17
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
# Robolectric offline:
./gradlew :app:testDebugUnitTest -ProbolectricDeps="C:/ruta/jars"
```

## Convenciones

- Clean Architecture + MVVM por feature; sin sobre-modularización.
- Estado con `StateFlow`; UI stateless cuando sea posible.
- Colores/espaciados desde `core/designsystem` (no valores sueltos).
- Strings en `values/strings.xml` (en) y `values-es/strings.xml` (es).
- Lógica de SMS detrás de `SmsGateway`; `FakeSmsGateway` solo en pruebas.
- Los cambios de esquema Room requieren versión + migración + test (actual: versión 5).
- Autenticación: `SessionManager` es la fuente de verdad; `AuthState` decide el grafo de
  navegación; `AccountContextManager` expone cuenta/permisos a la UI (el backend siempre revalida).
- Dispositivos: `DeviceSessionManager` (credenciales por cuenta) y `DeviceContextManager`
  (vínculo local). Integraciones: `ApiKeyRepository` + `ApiKeySecretStore` (secreto en memoria).
- Actualizar `../docs/IMPLEMENTATION_STATUS.md` y `DECISIONS.md` si cambia el alcance; el
  detalle está en `docs/AUTH_FLOW.md`, `SECURE_TOKEN_STORAGE.md`, `ACCOUNT_SWITCHING.md`,
  `LOCAL_DATA_ISOLATION.md`, `DEVICE_REGISTRATION_FLOW.md`, `DEVICE_TOKEN_STORAGE.md`,
  `DEVICE_ACCOUNT_ISOLATION.md`, `API_KEY_CREATION_FLOW.md` e `INTEGRATION_GUIDE.md`.
Envío remoto: `SMS_JOB_PROCESSOR.md`, `SMS_EXECUTION_GUARD.md`, `SMS_CALLBACKS_AND_SYNC.md`,
`SMS_MULTIPART_AND_SIM.md`, `REMOTE_SMS_UI.md` y `SMS_PHYSICAL_TEST_PLAN.md`.

## Verificación

Ejecuta `pnpm verify` antes de crear un commit. El comando ejecuta lint y las pruebas de
`devDebug` y `prodRelease`, compila los APK de ambas variantes y genera el AAB de producción.
Ejecuta `pnpm hooks:install` una vez por clon para activar el mismo control en `pre-commit`.
El hook detiene el commit si falla una tarea o si los archivos de Android o CI difieren
de los archivos preparados para el commit. Para ejecutar con la caché local, usa
`pnpm verify --offline` y define `ROBOLECTRIC_DEPS` si tienes los JAR de Robolectric en disco.

Revisa que las pantallas nuevas tengan estados de carga, vacío y error. Las pruebas físicas de SMS solo
con autorización del propietario y un destinatario de prueba; de lo contrario, documentarlas como pendientes.
## Fase 07 (28 nov 2026)

La app es el centro administrativo. Docs de referencia: `docs/DESIGN_SYSTEM.md`,
`UI_ARCHITECTURE.md`, `NAVIGATION.md`, `ONBOARDING.md`, `DASHBOARD.md`,
`USAGE_DASHBOARD.md`, `API_KEY_MANAGEMENT.md`, `INTEGRATIONS_GUIDE.md`,
`DEVICE_MANAGEMENT.md`, `SIM_MANAGEMENT.md`, `OFFLINE_EXPERIENCE.md`,
`ACCESSIBILITY.md`, `SCREEN_INVENTORY.md` y `PHASE_07_REPORT.md`.

Reglas nuevas: tokens §6 en `core/designsystem`; rutas en `Destinations.kt`; secretos
nunca en navegación; las feature flags mostradas en Ajustes son informativas y el backend
siempre autoriza; `WEBHOOKS_UI_ENABLED` permanece deshabilitada.

## Fase 08 (28 nov 2026)

Webhooks en la app: `WEBHOOK_MANAGEMENT.md`, `WEBHOOK_DELIVERIES.md`,
`WEBHOOK_SECRET_SECURITY.md`; documentación para desarrolladores: `DEVELOPER_INTEGRATIONS.md`;
inventario actualizado en `SCREEN_INVENTORY.md`; informe en `PHASE_08_REPORT.md`.

Reglas nuevas: la sección de webhooks solo se navega con `WEBHOOKS_UI_ENABLED` activa (el
backend siempre autoriza); el secreto de firma vive solo en memoria (`WebhookSecretStore`) y
nunca en disco, logs, navegación ni `SavedStateHandle`; la copia usa `SecureClipboard`; el
reintento manual solo aparece en estados reintentables y puede fallar con `503` si el backend
tiene `WEBHOOK_REPLAY_ENABLED=false`; la app nunca firma, entrega ni valida webhooks.

## Fase 09 (29 nov 2026)

App lista para release interno: flavors `dev`/`staging`/`prod` con `versionName 1.0.0` y
`versionCode 1`, R8 y shrink en release, `FLAG_SECURE` en pantallas con secretos
(login, registro, recuperación, clave API creada/detalle, secreto de webhook) y
portapapeles con limpieza automática. Diagnóstico incluye **Copiar diagnóstico** con texto
saneado. Estado: **156/156** tests en `devDebug` y `prodRelease`, lint 0 errores.
El release sale **unsigned** hasta que el propietario aporte un keystore autorizado; no se
creó uno improvisado. Sin dispositivo físico en este entorno: pruebas de estabilidad
24/48/72 h y de segundo plano quedan ⏳. Reglas: no Firebase, no proveedores externos de
SMS, no leer SMS personales, no evadir restricciones del sistema. Documentación:
`docs/production/*` y `docs/USER_GUIDE_ES.md`; informe en `docs/PHASE_09_REPORT.md`.
