# Informe de fase 09.1 — Google y GitHub como proveedores de autenticación y registro

Fecha: 29 de noviembre de 2026 · Prompt 09.1 · Repositorios: `JaquiSoft.Api.JaquiSMS`
(NestJS 11) y `JaquiSoft.Mobile.JaquiSMS` (Android/Kotlin).

Leyenda: ✅ ejecutado y verificado en este equipo · ⚠️ implementado sin verificación física ·
⏳ pendiente de credenciales, dispositivo o entorno externo · ℹ️ decisión/nota.

**Alcance respetado:** los proveedores se **suman** al sistema existente. No se usó Firebase
Authentication, Auth0, Clerk ni Supabase Auth; no se creó un frontend web administrativo ni
repositorios adicionales; no se modificó JaquiLead ni otros proyectos JaquiSoft; no se
reemplazó la autenticación local; no se tocó el motor SMS; no se introdujeron secretos OAuth en
el APK, `BuildConfig`, git, logs ni documentación; no se usaron WebViews embebidas; no se
vinculan cuentas por coincidencia de correo; no se desplegó a producción ni se registraron
aplicaciones OAuth externas sin autorización. La fase 10 no se inició.

---

## 1. Estado inicial

- Autenticación local completa desde fases anteriores: registro, verificación de correo,
  recuperación, login, refresh rotativo, sesiones y logout; cuentas/roles y multitenencia.
- Dispositivos, API Keys, gateway opt-in, envío remoto, dashboard y webhooks funcionando con
  sus pruebas. No existían proveedores sociales ni modelo de identidades externas.
- Dos repositorios en el workspace; sin Docker, sin Python y sin dispositivos/emuladores, con
  JDK 17 portable y Robolectric para pruebas Android.
- Documentación de fases 01–09 y del workspace (`ROADMAP`, `IMPLEMENTATION_STATUS`,
  `DECISIONS`).

Objetivo de la fase: agregar Google y GitHub como **vías adicionales** de inicio de sesión y
registro, con vinculación de cuentas, protección del último método y configuración de
contraseña local, sin duplicar usuarios ni permitir toma de cuentas.

## 2. Arquitectura implementada

### Backend (NestJS)

```
OAuthController (público, rate limit por endpoint)
   ├─ GET  /auth/providers
   ├─ POST /auth/oauth/google/challenge
   ├─ POST /auth/oauth/google
   ├─ POST /auth/oauth/github/start
   ├─ GET  /auth/oauth/github/callback  ──302──► App Link (?code&tx&status | ?error&tx)
   ├─ POST /auth/oauth/exchange
   └─ POST /auth/oauth/complete-registration
                    │
                    ▼
           SocialAuthService  ──► AuthProviderFactory ──► GoogleAuthProvider (ID token)
                    │                                 └──► GithubAuthProvider (code + user/emails)
                    ├──► UserAuthIdentitiesService (Mongo: user_auth_identities)
                    ├──► OAuthTransactionService (Redis: state/nonce/PKCE, TTL, replay)
                    ├──► UsersService / AccountsService / SessionService (reutiliza la sesión JaquiSMS)
                    └──► AuditService (eventos AUTH_*)
```

- **Google**: `challenge` entrega `challengeId` + `nonce`; la app obtiene el ID token con
  Credential Manager y lo envía a `POST /auth/oauth/google`. El backend verifica firma,
  `aud`, `iss`, `exp` y el `nonce` del challenge.
- **GitHub**: `start` crea la transacción (PKCE + `state`) y devuelve la URL de autorización;
  el callback valida `state`, canjea el `code`, lee `/user` y `/user/emails` con
  `read:user user:email`, y redirige al App Link con un **código de intercambio de un solo
  uso**. La app lo canjea en `POST /auth/oauth/exchange`.
- **Resultados posibles**: sesión JaquiSMS emitida (mismos tokens/refresh que el login local),
  `REGISTRATION_REQUIRED` con token de registro, `LINKED` o error tipado (`OAuth*`, `AUTH_*`).
- **Sin vínculo por correo**: la identidad se resuelve por `{provider, providerUserId}`; el
  correo es solo metadato. Si el proveedor no está vinculado a ningún usuario y el correo ya
  pertenece a una cuenta, se exige `AUTH_ACCOUNT_LINK_REQUIRED` (vincular desde sesión).

### Android (Kotlin + Compose)

```
Login/Registro ─► AuthRepository ─► AuthApiProvider ─► /auth/oauth/*
       │                ▲
       ├─ SocialAuthController (Credential Manager / Custom Tabs)
       │        └─ MainActivity recibe el App Link y valida host+ruta (OkHttp)
       └─ Ajustes → Seguridad → Métodos de acceso
                              ├─ AccessMethodsScreen (vincular/desvincular)
                              └─ PasswordSetupScreen (contraseña local)
```

- `SocialAuthController` orquesta Google (Credential Manager) y GitHub (Custom Tabs), publica
  `SocialAuthStatus` y resuelve el callback; la sesión final se guarda solo en
  `SecureSecretStore`.
- El callback exige `https`, host y ruta iguales a `BuildConfig.OAUTH_ANDROID_RETURN_URL`;
  enlaces ajenos, sin `tx` o con transacción desconocida se ignoran o se rechazan.
- `AccessMethodsViewModel` recarga al volver de la Custom Tab (`ON_RESUME`) y gestiona
  reautenticación con contraseña, avisos de vinculado/desvinculado y diálogos de confirmación.

## 3. Archivos creados

**Backend (`JaquiSoft.Api.JaquiSMS`)**

- `src/modules/auth/schemas/user-auth-identity.schema.ts`
- `src/modules/auth/identities/user-auth-identities.service.ts`
- `src/modules/auth/oauth/oauth-transaction.service.ts`
- `src/modules/auth/oauth/oauth-transaction.service.spec.ts`
- `src/modules/auth/providers/interfaces/auth-provider.interface.ts`
- `src/modules/auth/providers/auth-provider.factory.ts`
- `src/modules/auth/providers/google/google-auth.provider.ts`
- `src/modules/auth/providers/github/github-auth.provider.ts`
- `src/modules/auth/dto/oauth.dto.ts`
- `src/modules/auth/oauth.controller.ts`
- `src/modules/auth/social-auth.service.ts`
- `src/modules/auth/user-auth-methods.controller.ts`
- `test/phase09_1.e2e-spec.ts`
- `docs/auth/SOCIAL_AUTH_ARCHITECTURE.md`
- `docs/auth/GOOGLE_AUTH_SETUP.md`
- `docs/auth/GITHUB_AUTH_SETUP.md`
- `docs/auth/OAUTH_SECURITY.md`
- `docs/auth/ACCOUNT_LINKING.md`
- `docs/auth/AUTH_PROVIDER_CONTRACT.md`
- `docs/auth/SOCIAL_AUTH_TESTING.md`
- `docs/PHASE_09_1_REPORT.md` (este informe)

**Android (`JaquiSoft.Mobile.JaquiSMS`)**

- `app/src/main/java/com/jaquisoft/jaquisms/features/auth/SocialAuthController.kt`
- `app/src/main/java/com/jaquisoft/jaquisms/features/auth/CompleteRegistrationScreen.kt`
- `app/src/main/java/com/jaquisoft/jaquisms/features/auth/CompleteRegistrationViewModel.kt`
- `app/src/main/java/com/jaquisoft/jaquisms/features/security/AccessMethodsScreens.kt`
- `app/src/main/java/com/jaquisoft/jaquisms/features/security/AccessMethodsViewModel.kt`
- `app/src/main/java/com/jaquisoft/jaquisms/features/security/PasswordSetupScreen.kt`
- `app/src/main/java/com/jaquisoft/jaquisms/features/security/PasswordSetupViewModel.kt`
- `app/src/test/java/com/jaquisoft/jaquisms/data/repository/SocialAuthRepositoryTest.kt` (11)
- `app/src/test/java/com/jaquisoft/jaquisms/features/auth/SocialAuthControllerTest.kt` (6)
- `docs/auth/GOOGLE_SIGN_IN_ANDROID.md`, `GITHUB_SIGN_IN_ANDROID.md`,
  `ANDROID_APP_LINKS.md`, `SOCIAL_AUTH_UI.md`, `CONNECTED_PROVIDERS.md`,
  `SOCIAL_AUTH_TEST_MATRIX.md`
- `docs/PHASE_09_1_REPORT.md` (este informe)

## 4. Archivos modificados

**Backend**

- `src/config/configuration.ts` y `src/config/env.validation.ts` — bloque `oauth` y validación
  Joi; el arranque falla si un proveedor habilitado no tiene sus parámetros.
- `src/common/errors/error-code.ts` — 24 códigos nuevos de fase 09.1.
- `src/modules/auth/auth.module.ts` — registro de controladores, servicios y proveedores.
- `src/app.setup.ts` — `GET /.well-known/assetlinks.json` en la raíz del host (fuera de
  `/api/v1`).
- `.env.example`, `.env.production.example` — variables OAuth y de App Links con valores vacíos
  (sin secretos).
- `README.md`, `ARCHITECTURE.md`, `SECURITY.md` — sección/resumen de fase 09.1.

**Android**

- `core/auth/AuthModels.kt` — `SocialProvider`, estado de registro social, flags de acceso.
- `core/network/auth/{AuthDtos,AuthApi,AuthApiProvider}.kt` — DTOs y llamadas sociales.
- `data/repository/AuthRepository.kt` — challenge, Google, GitHub start/exchange, registro,
  vínculos, métodos de acceso y configuración de contraseña.
- `features/auth/{AuthViewModels,LoginScreen,RegisterScreen}.kt` — botones sociales y estado.
- `MainActivity.kt` — entrega del App Link a `SocialAuthController` (`onCreate`/`onNewIntent`).
- `navigation/{Destinations,JaquiSmsNavHost}.kt` — rutas `access_methods` y `password_setup`.
- `features/sessions/SessionsScreens.kt` — acceso a «Métodos de acceso».
- `app/build.gradle.kts` — dependencias Credential Manager/browser y
  `BuildConfig.OAUTH_ANDROID_RETURN_URL` / `GOOGLE_WEB_CLIENT_ID` (vacío por flavor).
- `app/src/main/AndroidManifest.xml` — intent-filter `autoVerify` para
  `https://api.jaquisms.jaquisoft.com/auth/mobile/callback`.
- `res/values/strings.xml` y `res/values-es/strings.xml` — textos nuevos en inglés/español.
- `README.md`, `ARCHITECTURE.md`, `SECURITY.md` — sección/resumen de fase 09.1.

## 5. Dependencias agregadas

- Backend: `google-auth-library@^9.15.0` (verificación del ID token de Google). No se agregó
  ningún SDK de Firebase/Auth0/Clerk/Supabase. Redis ya existía (`ioredis`).
- Android: `androidx.credentials:credentials:1.3.0`,
  `androidx.credentials:credentials-play-services-auth:1.3.0`,
  `com.google.android.libraries.identity.googleid:googleid:1.1.1` (Credential Manager) y
  `androidx.browser:browser:1.8.0` (Custom Tabs).
- No se añadieron permisos nuevos al manifiesto.

## 6. Colecciones e índices

**MongoDB — `user_auth_identities`** (una fila por vínculo externo):

| Campo | Nota |
| --- | --- |
| `publicId` | único, índice |
| `userId` | `ObjectId` de `User`, índice |
| `provider` | `google` \| `github`, índice |
| `providerUserId` | sujeto estable del proveedor (`sub` / id numérico) |
| `providerEmail`, `emailVerified` | metadato, nunca usado para vincular |
| `displayName`, `avatarUrl` | metadato opcional |
| `status` | `ACTIVE` \| `DISCONNECTED` |
| `linkedAt`, `lastLoginAt`, `disconnectedAt` | auditoría |

Índices: `{ provider, providerUserId }` **único** y `{ userId, status }`.

**Redis — estado efímero:** transacción OAuth (nonce, `state`, `code_verifier`,
`returnChallenge`, `intent`, `userId`) con TTL `OAUTH_TRANSACTION_TTL_SECONDS=600`; código de
intercambio de un solo uso con TTL `OAUTH_EXCHANGE_CODE_TTL_SECONDS=60`. MongoDB sigue siendo
la fuente de verdad de usuarios y vínculos.

## 7. Endpoints

Públicos (sin JWT de usuario):

| Método y ruta | Rate limit | Resultado |
| --- | --- | --- |
| `GET /api/v1/auth/providers` | — | Proveedores habilitados y configurados |
| `POST /api/v1/auth/oauth/google/challenge` | 20 / 300 s | `challengeId`, `nonce`, client ID |
| `POST /api/v1/auth/oauth/google` | 20 / 300 s | Sesión, registro o vínculo |
| `POST /api/v1/auth/oauth/github/start` | 20 / 300 s | URL de autorización + `transactionId` |
| `GET /api/v1/auth/oauth/github/callback` | 30 / 300 s | `302` al App Link con `code`/`tx` o `error` |
| `POST /api/v1/auth/oauth/exchange` | 20 / 300 s | Sesión, registro o vínculo |
| `POST /api/v1/auth/oauth/complete-registration` | 5 / 900 s | `201` con sesión nueva |

Autenticados (`Bearer` de usuario):

| Método y ruta | Rate limit | Resultado |
| --- | --- | --- |
| `GET /api/v1/users/me/auth-providers` | — | Contraseña local + proveedores vinculados |
| `POST /api/v1/users/me/auth-providers/:provider/link` | 10 / 900 s | Inicia vinculación (reauth) |
| `DELETE /api/v1/users/me/auth-providers/:provider` | — | Desvincula con protección del último método |
| `POST /api/v1/users/me/password/setup` | 5 / 900 s | Define contraseña local |

Infraestructura: `GET /.well-known/assetlinks.json` (raíz del host, sin prefijo `api`).

## 8. Variables de entorno

| Variable | Default | Nota |
| --- | --- | --- |
| `AUTH_LOCAL_ENABLED` | `true` | Mantiene el login existente |
| `AUTH_GOOGLE_ENABLED` | `false` | Requiere `GOOGLE_OAUTH_WEB_CLIENT_ID` |
| `AUTH_GITHUB_ENABLED` | `false` | Requiere client ID/secret/callback |
| `AUTH_PROVIDER_LINKING_ENABLED` | `true` | Permite vincular/desvincular |
| `GOOGLE_OAUTH_WEB_CLIENT_ID` | vacío | Client ID público |
| `GITHUB_OAUTH_CLIENT_ID` / `_SECRET` / `_CALLBACK_URL` | vacíos | Solo backend; nunca en el APK |
| `OAUTH_TRANSACTION_TTL_SECONDS` | `600` (60–3600) | Vida de la transacción |
| `OAUTH_EXCHANGE_CODE_TTL_SECONDS` | `60` (30–300) | Código de un solo uso |
| `OAUTH_ANDROID_RETURN_URL` | `https://api.jaquisms.jaquisoft.com/auth/mobile/callback` | App Link |
| `ANDROID_ASSETLINKS_PACKAGES` | tres paquetes | Para `assetlinks.json` |
| `ANDROID_ASSETLINKS_SHA256` | vacío | Huellas del certificado |
| `AUTH_MOCK_PROVIDERS` | `false` | Solo pruebas; el arranque lo rechaza en producción |

Los archivos `.env.example` y `.env.production.example` contienen las claves **sin valores
reales**. La validación de arranque exige los parámetros cuando un proveedor está habilitado.

## 9. Configuración Google

1. Proyecto en Google Cloud + pantalla de consentimiento OAuth (externo o interno).
2. Crear **Web client ID** (público) e informarlo en `GOOGLE_OAUTH_WEB_CLIENT_ID` y, para la
   app, en `GOOGLE_WEB_CLIENT_ID` del flavor correspondiente.
3. Si se usa un cliente Android, registrar el `applicationId` del flavor
   (`com.jaquisoft.jaquisms`, `.dev` o `.staging`) y la huella SHA-1 del certificado.
4. Obtener la huella con `.\gradlew.bat signingReport` (documentado en
   `docs/auth/GOOGLE_SIGN_IN_ANDROID.md`).
5. No se requiere `client_secret` en la app: el ID token se verifica en el backend.

Estado actual: `GOOGLE_WEB_CLIENT_ID` está **vacío** en los tres flavors; el backend recibe el
client ID desde el challenge cuando está configurado. Por eso el flujo real es ⏳ hasta
completar este paso.

## 10. Configuración GitHub

1. Crear una **OAuth App** (no GitHub App) en la cuenta/organización autorizada.
2. `Authorization callback URL`:
   `https://api.jaquisms.jaquisoft.com/api/v1/auth/oauth/github/callback` (debe coincidir
   exactamente con `GITHUB_OAUTH_CALLBACK_URL`).
3. Copiar client ID/secret al backend (`GITHUB_OAUTH_CLIENT_ID`, `GITHUB_OAUTH_CLIENT_SECRET`).
4. Activar `AUTH_GITHUB_ENABLED=true` y reiniciar con la configuración completa.
5. Scopes solicitados: solo `read:user user:email`. No se guarda el access token de GitHub.

## 11. Configuración Android

- `BuildConfig.OAUTH_ANDROID_RETURN_URL` =
  `https://api.jaquisms.jaquisoft.com/auth/mobile/callback` (constante en `build.gradle.kts`).
- Intent filter `autoVerify` en `MainActivity` para ese host y esa ruta; `MainActivity` entrega
  el enlace a `SocialAuthController` en `onCreate`/`onNewIntent`.
- El callback se valida con OkHttp (`scheme=https`, host y ruta exactos) antes de usarlo.
- Dependencias Credential Manager + Custom Tabs (ver §5); sin WebView.
- `assetlinks.json` debe publicarse en el dominio para que Android verifique el App Link; el
  backend lo sirve en `/.well-known/assetlinks.json` a partir de
  `ANDROID_ASSETLINKS_PACKAGES` y `ANDROID_ASSETLINKS_SHA256`.
- `GOOGLE_WEB_CLIENT_ID` vacío por defecto; debe configurarse por flavor para el flujo real.

## 12. Pantallas implementadas

| Pantalla | Estado | Nota |
| --- | --- | --- |
| Login con botones Google/GitHub y estado del flujo | ⚠️ | compilada; UI en dispositivo ⏳ |
| Registro con vía social | ⚠️ | reutiliza el flujo social |
| Completar registro social (nombre, correo, términos) | ⚠️ | `CompleteRegistrationScreen` |
| Métodos de acceso (correo local, Google, GitHub, vincular/desvincular) | ⚠️ | desde Ajustes → Seguridad |
| Configuración de contraseña local | ⚠️ | `PasswordSetupScreen` |
| Diálogo de reautenticación y confirmación de desvinculación | ⚠️ | en Métodos de acceso |
| Aviso de espera del navegador (GitHub) | ⚠️ | `awaitingBrowser` |

Todas compilan y tienen textos en inglés/español; no se ejecutaron en emulador ni dispositivo.

## 13. Resultados de pruebas

**Backend**

| Comprobación | Resultado |
| --- | --- |
| `pnpm typecheck` | ✅ sin errores |
| `pnpm lint` | ✅ sin errores |
| `pnpm build` | ✅ |
| Unitarias | ✅ **82/82** en 17 suites |
| e2e | ✅ **197/197** en 12 suites |
| `phase09_1.e2e-spec.ts` | ✅ 13/13 casos |

Los e2e usan proveedores **simulados** (`AUTH_MOCK_PROVIDERS`) para Google/GitHub; no se
llamó a los servicios reales.

**Android**

| Comprobación | Resultado |
| --- | --- |
| `testDevDebugUnitTest` | ✅ **173/173** en 35 suites, 0 fallos |
| `SocialAuthRepositoryTest` | ✅ 11/11 |
| `SocialAuthControllerTest` | ✅ 6/6 |
| `lintDevDebug` | ✅ 0 errores / 116 warnings (1 falso positivo de CredentialManager) |

## 14. Resultados de compilación

| Tarea | Resultado |
| --- | --- |
| Backend `pnpm build` | ✅ |
| Android `assembleDevDebug` | ✅ |
| Android `assembleProdDebug` | ✅ |
| Android `assembleProdRelease` | ✅ (unsigned, sin keystore autorizado) |

APK de desarrollo: 24.689.196 bytes (~23,5 MiB). Release: 3.929.133 bytes (~3,7 MiB).
No se firmó ni distribuyó el release.

## 15. Ruta del APK

- Desarrollo: `JaquiSoft.Mobile.JaquiSMS/app/build/outputs/apk/dev/debug/app-dev-debug.apk`
- Release sin firmar:
  `JaquiSoft.Mobile.JaquiSMS/app/build/outputs/apk/prod/release/app-prod-release-unsigned.apk`

## 16. Riesgos

| Riesgo | Mitigación / estado |
| --- | --- |
| Flujos reales de Google/GitHub no probados | ⏳ requiere credenciales autorizadas y dispositivo |
| `GOOGLE_WEB_CLIENT_ID` vacío en los flavors | Configuración manual documentada (§9); sin ella el flujo real no arranca |
| `assetlinks.json` no publicado en el dominio | GitHub no abrirá la app; publicar con huellas de firma |
| Dependencia de Redis para transacciones | Sin Redis los flujos sociales no se completan; el login local no usa estas transacciones |
| GitHub sin correo verificado | Se exige correo y verificación (§ `OAUTH_EMAIL_REQUIRED`) |
| Correo del proveedor distinto al de la cuenta | Se bloquea con `AUTH_ACCOUNT_LINK_REQUIRED` (sin auto-vínculo) |
| Revocación externa del acceso | El siguiente login falla con error tipado; no deja sesión fantasma |
| Warning de lint `CredentialManagerSignInWithGoogle` | Falso positivo documentado; la comprobación de tipo existe |
| Release sin firma | Por diseño: no se creó keystore sin autorización |

## 17. Bloqueos

1. No existen credenciales OAuth reales autorizadas ni apps registradas en Google/GitHub.
2. No se controla aún la publicación de `assetlinks.json` en el dominio real.
3. No hay emulador ni dispositivo para ejecutar la UI y los flujos reales.
4. Docker/Python no instalados; las pruebas usan Mongo en memoria y proveedores simulados.

Ningún bloqueo se resolvió simulando resultados: lo marcado ⏳ sigue pendiente.

## 18. Pruebas reales pendientes

Matriz manual (detalle en `docs/auth/SOCIAL_AUTH_TESTING.md` y
`docs/auth/SOCIAL_AUTH_TEST_MATRIX.md`):

1. Google cuenta nueva → registro → sesión.
2. Google usuario ya vinculado → sesión directa.
3. Google con correo de otra cuenta → `AUTH_ACCOUNT_LINK_REQUIRED`.
4. Cancelar selector de Google → `OAUTH_CANCELLED`.
5. GitHub cuenta nueva con correo verificado → registro sin pedir correo.
6. GitHub con correo privado/no verificado → pedir correo + verificación.
7. Cancelar autorización en GitHub → `OAUTH_CANCELLED`.
8. Revocación externa → error tipado sin sesión fantasma.
9. Cambio de correo en el proveedor → identidad intacta, metadato actualizado.
10. Vincular desde Ajustes con contraseña → `LINKED`.
11. Desvincular el último método → `AUTH_LAST_METHOD_PROTECTION`.
12. App Link en debug/staging/release → abre la app y completa el flujo.
13. Configurar contraseña local en cuenta solo-social y luego iniciar sesión local.

## 19. Instrucciones manuales necesarias

1. **Google Cloud**: crear proyecto, consentimiento, Web client ID y (si aplica) cliente
   Android con `applicationId` + SHA-1 de `signingReport`.
2. **GitHub**: crear OAuth App con callback exacto y scopes mínimos; guardar credenciales en el
   backend.
3. **Backend**: definir `GOOGLE_OAUTH_WEB_CLIENT_ID`, `GITHUB_OAUTH_*`, activar las flags,
   reiniciar y verificar `GET /api/v1/auth/providers`.
4. **Dominio**: publicar `/.well-known/assetlinks.json` con paquetes y huellas reales.
5. **Android**: definir `GOOGLE_WEB_CLIENT_ID` por flavor, recompilar, instalar y probar los
   13 escenarios del §18 en dispositivo.
6. No ejecutar estos pasos ni desplegar sin autorización expresa.

## 20. Estado de preparación para producción

- **Implementación**: terminada en backend y Android ✅ (compila, lint y pruebas automáticas en
  verde).
- **Autenticación social real**: **no verificada** ⏳. No hay credenciales, App Links publicados
  ni pruebas en dispositivo.
- **Sistema existente**: el login/registro local, recuperación, verificación, sesiones, cuentas,
  dispositivos y API Keys siguen intactos y cubiertos por las suites previas ✅.
- **Producción**: la fase 09.1 **no se declara lista para producción** hasta completar §18 y
  §19 con credenciales autorizadas y evidencia real. No se desplegó nada.

**Fin del informe de fase 09.1.** No se inicia la fase 10.