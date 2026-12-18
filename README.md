# JaquiSoft.Mobile.JaquiSMS

Aplicación Android nativa (Kotlin + Jetpack Compose) de **JaquiSMS Gateway**. Fase 10.7:
JaquiSMS Connect sobre la app comercial simplificada de la fase 10.5 — 3 pestañas (Inicio,
Conexión, Ajustes), onboarding de 3 pasos, gateway opt-in, Device Auth, API
Keys/Integraciones, webhooks, motor SMS nativo y vinculación JaquiLead por QR, código manual
`XXXX-XXXX` o App Link en la pestaña Conexión. `CAMERA` se solicita solo en tiempo de
ejecución al abrir el escáner; sin Firebase/FCM ni lectura de SMS personales.

Package: `com.jaquisoft.jaquisms` · Nombre visible: **JaquiSMS Gateway** · minSdk 26 · compileSdk/targetSdk 35

## Stack

- Kotlin 2.0.21, Gradle 8.11.1 (wrapper incluido), AGP 8.7.3, JDK 17
- Jetpack Compose + Material 3, Navigation Compose
- Coroutines + StateFlow, Hilt, Retrofit + OkHttp (WebSocket), kotlinx.serialization
- Room, WorkManager (limpieza de historial y recuperación acotada del gateway), Android
  Keystore (almacén de secretos)
- JUnit, MockWebServer, Robolectric

Sin Firebase, sin Google Play Services innecesarios, sin Flutter/React Native.

## Requisitos del entorno

- JDK 17 (`JAVA_HOME`)
- Android SDK con platform 35 (`ANDROID_HOME` o `local.properties`)
- No se requiere Gradle instalado: usar `./gradlew`

```bash
export JAVA_HOME=/ruta/al/jdk-17
export ANDROID_HOME=$HOME/AppData/Local/Android/Sdk   # Windows/Git Bash
```

## Compilar y probar

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

APK de salida: `app/build/outputs/apk/debug/app-debug.apk`.

Con sabores (`dev`/`staging`/`prod`), los comandos reales son
`:app:assembleDevDebug`, `:app:testDevDebugUnitTest` y `:app:lintDevDebug`.

## Experiencia simplificada (fase 10.5)

- **Inicio**: estado del gateway en lenguaje de usuario, una sola acción, dispositivo,
  SIM, permisos, SMS de hoy/pendientes y actividad reciente.
- **Conexión**: API URL, Device ID, SIM, API Key principal (enmascarada), reemplazar/crear
  credencial y guía JaquiLead.
- **Ajustes**: cuenta, dispositivo, aplicación, actualizaciones, ayuda y opciones avanzadas.
- Onboarding post-login de 3 pasos (permisos, dispositivo, credencial), omitible; usuarios
  existentes conservan sesión, dispositivo, SIM, claves e historial.

Documentación: `docs/SIMPLIFIED_UI.md`, `docs/NAVIGATION_REDESIGN.md`,
`docs/ONBOARDING_FLOW.md`, `docs/PERMISSIONS_FLOW.md`, `docs/CREDENTIALS_FLOW.md`,
`docs/ADVANCED_SETTINGS.md`, `docs/USER_MIGRATION.md`, `docs/PHASE_10_5_REPORT.md`.

Resultado fase 06 (28 nov 2026): `testDebugUnitTest` **138/138** pruebas OK (28 clases),
`assembleDebug` OK y `lintDebug` sin errores, incluyendo Room 4→5, agregación de resultados,
política de ventana, DAOs remotos y envío remoto del `FakeSmsGateway`. Las pantallas nuevas
aún **no** se verificaron en emulador/dispositivo y no se ejecutaron envíos reales. Detalle en
[`docs/PHASE_06_REPORT.md`](docs/PHASE_06_REPORT.md).

### Robolectric sin red

En entornos con proxy TLS que Java no confía (antivirus/corporativo), descargue una vez
`android-all-instrumented-15-robolectric-12650502-i7.jar` desde Maven Central a una carpeta
local y ejecute:

```bash
./gradlew :app:testDebugUnitTest -ProbolectricDeps="C:/ruta/a/jars-robolectric"
```

También puede configurar un truststore de Gradle en `~/.gradle/gradle.properties`:

```properties
org.gradle.jvmargs=-Djavax.net.ssl.trustStore=/ruta/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

## Ejecutar en el dispositivo

1. Backend en marcha (`docker compose up -d` o `pnpm start:dev`). El APK usa por defecto
   `http://10.0.2.2:3100/`; arranque el backend con `PORT=3100` o cambie la URL en Ajustes.
2. Emulador Android: la URL por defecto `http://10.0.2.2:3100/` apunta al host.
3. Celular físico en la misma red: en Ajustes → URL de la API, usar `http://<IP-LAN-del-PC>:3100/`.
4. Celular por USB con `adb reverse`:

```bash
adb reverse tcp:3100 tcp:3100
# luego use http://127.0.0.1:3100/ en la app
```

5. Backend remoto: usar `https://` y una URL WSS; el cleartext está deshabilitado en release.

La app solo acepta HTTP en redes de desarrollo mediante `network_security_config.xml`
(localhost, 10.0.2.2/10.0.3.2 y rangos privados LAN). La validación TLS no se desactiva.

### Token del WebSocket de diagnóstico

- Debug: `WS_DIAGNOSTIC_TOKEN = "dev-diagnostic-token-change-me"` (coincide con `.env.example` del backend).
- Release: vacío ⇒ el diagnóstico permanece deshabilitado.

Se configura en `app/build.gradle.kts` (`buildConfigField`). No es un secreto de producción.

## Flujo actual

1. Splash → (onboarding si es la primera vez) → Login / Registro.
2. Registro → verificación por código de email → login.
3. Dashboard: cuenta activa, dispositivo actual, Device ID, estado de registro, motor SMS
   local, interruptor y estado del gateway, SIM, número de dispositivos y claves activas.
4. Dispositivos: registrar este celular, listar, buscar/filtrar, detalle, ajustes,
   pausar/reanudar/revocar. Las credenciales de dispositivo se guardan cifradas por cuenta.
5. Cuentas: selector si hay varias; Ajustes de organización, miembros, invitaciones, auditoría.
6. Perfil, seguridad y sesiones, auditoría de la cuenta.
7. SMS de prueba (fase 02): E.164, segmentos, SIM, confirmación explícita y callbacks.
8. Historial aislado por scope (`LOCAL` sin sesión, `ACC:<cuenta>` con sesión).
9. Integraciones: dispositivo seleccionado, URL, Device ID y SIM copiables; API Keys con
   wizard de 5 pasos, clave mostrada una sola vez y detalle con rotación/revocación; guía de
   integración contra `POST /api/v1/integrations/validate` y prueba de conexión real.
10. Estado del gateway: interruptor opt-in, estado, configuración recibida, eventos y comandos
    recientes, refrescar/reconectar y subir diagnóstico. En segundo plano el gateway permanece
    visible mediante notificación continua mientras esté activado.

Nada se envía automáticamente. Los SMS de prueba y los envíos remotos requieren acción y
confirmación del usuario; la autorización de ejecución remota está desactivada por defecto.

## Estructura

```text
app/src/main/java/com/jaquisoft/jaquisms/
├── core/          # auth, deviceauth, gateway, network (REST + auth + deviceauth), websocket,
│                  # database, security, permissions, designsystem, utils, di
├── data/          # DTOs, mappers, repositories (Auth, Account, Device, ApiKey, Gateway, SMS,
│                  # Health, Settings), engine SMS
├── domain/        # modelos y SmsGateway (Android + Fake)
├── features/      # auth, accounts, profile, sessions, dashboard, devices, gateway,
│                  # integrations, diagnostics, sms, remote, history, settings, splash
├── workers/       # limpieza de historial, recuperación SMS, gateway y sincronización remota
├── navigation/    # rutas y bottom bar
└── MainActivity.kt
```

## Documentación

- `ARCHITECTURE.md` — capas, autenticación, SMS, persistencia y WebSocket
- `SECURITY.md` — permisos, datos, tokens, Keystore, TLS
- `docs/AUTH_FLOW.md` — estados, flujos y refresh single-flight
- `docs/SECURE_TOKEN_STORAGE.md` — almacenamiento cifrado de tokens
- `docs/ACCOUNT_SWITCHING.md` — cuentas, roles y contexto multitenant
- `docs/LOCAL_DATA_ISOLATION.md` — scopes del historial y migración 2→3
- `docs/DEVICE_REGISTRATION_FLOW.md` — registro de dispositivo y vínculo local
- `docs/DEVICE_TOKEN_STORAGE.md` — credenciales de dispositivo en Keystore
- `docs/DEVICE_ACCOUNT_ISOLATION.md` — aislamiento de dispositivos por cuenta
- `docs/API_KEY_CREATION_FLOW.md` — wizard, clave de una sola vez y rotación
- `docs/INTEGRATION_GUIDE.md` — guía de integración en la app
- `docs/ANDROID_BACKGROUND_EXECUTION.md` — investigación de segundo plano (con actualización
  de fase 05)
- `docs/GATEWAY_RUNTIME.md` — runtime del gateway, estados y transporte
- `docs/FOREGROUND_SERVICE.md` — servicio, tipo `dataSync` y notificación
- `docs/RECONNECTION_STRATEGY.md` · `docs/WORKMANAGER_RECOVERY.md` ·
  `docs/BATTERY_RESTRICTIONS.md` · `docs/GATEWAY_STATE_MACHINE.md` ·
  `docs/ANDROID_COMPATIBILITY_MATRIX.md` · `docs/PHYSICAL_DEVICE_TEST_PLAN.md`
- `docs/SMS_JOB_PROCESSOR.md` · `docs/SMS_EXECUTION_GUARD.md` ·
  `docs/SMS_CALLBACKS_AND_SYNC.md` · `docs/SMS_MULTIPART_AND_SIM.md` ·
  `docs/REMOTE_SMS_UI.md` · `docs/SMS_PHYSICAL_TEST_PLAN.md` — envío remoto (fase 06)
- `docs/PHASE_04_REPORT.md` · `docs/PHASE_05_REPORT.md` · `docs/PHASE_06_REPORT.md` ·
  `docs/PHASE_07_REPORT.md` · `docs/PHASE_08_REPORT.md` · `docs/PHASE_09_REPORT.md` ·
  `docs/PHASE_09_1_REPORT.md` — informes de fase
- `docs/WEBHOOK_MANAGEMENT.md` · `docs/WEBHOOK_DELIVERIES.md` ·
  `docs/WEBHOOK_SECRET_SECURITY.md` · `docs/DEVELOPER_INTEGRATIONS.md` — webhooks y recursos
  para desarrolladores (fase 08)
- `docs/auth/GOOGLE_SIGN_IN_ANDROID.md` · `docs/auth/GITHUB_SIGN_IN_ANDROID.md` ·
  `docs/auth/ANDROID_APP_LINKS.md` · `docs/auth/SOCIAL_AUTH_UI.md` ·
  `docs/auth/CONNECTED_PROVIDERS.md` · `docs/auth/SOCIAL_AUTH_TEST_MATRIX.md` —
  autenticación social (fase 09.1)
- `AGENTS.md` — guía para agentes
- `../docs/` — contexto, roadmap, estado, decisiones e informes de fase
## Fase 07 — centro administrativo (28 nov 2026)

Dashboard con datos reales, consumo con gráfico nativo y costo COP estimado, historial
paginado por cursor, detalle con timeline, pendientes, consentimiento/supresiones, guía de
integración multi-lenguaje, onboarding de 7 pasos y feature flags visibles en Ajustes.
Documentación: `docs/DESIGN_SYSTEM.md`, `docs/DASHBOARD.md`, `docs/USAGE_DASHBOARD.md`,
`docs/API_KEY_MANAGEMENT.md`, `docs/INTEGRATIONS_GUIDE.md`, `docs/SCREEN_INVENTORY.md` y
`docs/PHASE_07_REPORT.md`.

## Fase 08 — webhooks y documentación para desarrolladores (28 nov 2026)

Lista y detalle de webhooks, wizard de creación en 5 pasos (nombre/URL → eventos → filtros →
revisión → confirmación), revelado del secreto de firma **solo en memoria** con copia segura,
historial de entregas con intentos y reintento manual, rotación de secreto con confirmación y
evento de prueba que nunca envía SMS. La sección se muestra solo si `WEBHOOKS_UI_ENABLED` está
activa en backend. Documentación de API (errores, rate limit, idempotencia, webhooks, Swagger,
sandbox) y ejemplos cURL/Node/NestJS/JS/Python/PHP/C#/Java con verificación de firma.
Ver `docs/WEBHOOK_MANAGEMENT.md`, `docs/WEBHOOK_DELIVERIES.md`,
`docs/WEBHOOK_SECRET_SECURITY.md`, `docs/DEVELOPER_INTEGRATIONS.md` y `docs/PHASE_08_REPORT.md`.

## Fase 09 — preparación de release (29 nov 2026)

- **Flavors**: `dev` (`com.jaquisoft.jaquisms.dev`), `staging`
  (`com.jaquisoft.jaquisms.staging`), `prod` (`com.jaquisoft.jaquisms`);
  `versionName 1.0.0`, `versionCode 1`.
- **Build release**: R8 + `shrinkResources` activos; APK en
  `app/build/outputs/apk/prod/release/app-prod-release-unsigned.apk`.
- **Firma**: `keystore.properties.example` y `docs/production/ANDROID_SIGNING.md`;
  sin keystore autorizado el release queda unsigned (no se creó uno improvisado).
- **Pruebas**: **156/156** en `devDebug` y `prodRelease`; lint 0 errores / 110 warnings.
- **Seguridad**: `FLAG_SECURE` en 6 pantallas con secretos, portapapeles con limpieza
  automática, `usesCleartextTraffic=false`, `allowBackup=false`, BootReceiver deshabilitado.
- **Guias**: `docs/production/*` (release, firma, distribución, fondo, batería,
  estabilidad, troubleshooting, checklist) y `docs/USER_GUIDE_ES.md`.
- Informe: `docs/PHASE_09_REPORT.md`.

## Fase 09.1 — Google y GitHub (29 nov 2026)

- **Inicio de sesión y registro social** sin reemplazar el sistema existente (correo/contraseña,
  recuperación y verificación siguen igual). Google usa **Credential Manager** (ID token, sin
  WebView); GitHub usa **Chrome Custom Tabs** con callback por **App Link**.
- **Enlace de cuenta** desde *Ajustes → Seguridad → Métodos de acceso*: vincular y desvincular
  Google/GitHub con reautenticación, protección del último método de acceso y sin vinculación
  automática por correo.
- **Registro social**: si el proveedor no está vinculado, se crea cuenta y empresa con una
  pantalla de confirmación; no se duplican usuarios.
- **Configuración de contraseña local** para cuentas creadas solo con proveedor social.
- **Seguridad**: validación de host/ruta del callback con `OkHttp` antes de procesar el enlace;
  los secretos OAuth viven solo en el backend (nunca en el APK).
- **Pruebas**: **173/173** en `devDebug` (35 suites); lint 0 errores / 116 warnings.
- **Builds**: `assembleDevDebug`, `assembleProdDebug` y `assembleProdRelease` correctos;
  APK de desarrollo en `app/build/outputs/apk/dev/debug/app-dev-debug.apk`.
- **Pendiente real**: pruebas contra Google/GitHub reales, publicación de `assetlinks.json` y
  credenciales OAuth autorizadas (⏳). Ver `docs/auth/SOCIAL_AUTH_TEST_MATRIX.md` e informe
  `docs/PHASE_09_1_REPORT.md`.
