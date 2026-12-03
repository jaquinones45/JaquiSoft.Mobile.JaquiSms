# Flujo de autenticación — Android

Fase 03 introduce identidad real de usuario (Access + Refresh). La fase 04 añade Device Auth
con credenciales separadas por cuenta; el detalle está en `DEVICE_TOKEN_STORAGE.md` y
`DEVICE_ACCOUNT_ISOLATION.md`. El flujo siguiente cubre solo la sesión de usuario.

## Máquina de estados

`SessionManager.state: StateFlow<AuthState>` es la única fuente de verdad; `MainActivity`
decide qué grafo mostrar en cada estado y no hay rutas privadas fuera de `Authenticated`.

| Estado | UI | Entrada | Salida |
| --- | --- | --- | --- |
| `Initializing` | `SplashScreen` | arranque, `bootstrap()` en curso | cualquier otro estado |
| `Unauthenticated` | grafo `AuthNavHost` (onboarding → login / registro / recuperación) | sin refresh token, logout, verificación completada, expiración reconocida | `EmailVerificationRequired`, `Authenticated`, `AccountSelectionRequired` |
| `EmailVerificationRequired(email)` | `EmailVerificationScreen` (pantalla completa, sin back) | `register` OK o `login` → 403 `EMAIL_NOT_VERIFIED` | `Unauthenticated` al verificar o cancelar |
| `Authenticated(user, accounts, activeAccount)` | `AuthenticatedApp` (bottom nav Inicio · Historial · Integraciones · Ajustes) | login/registro con 1 cuenta o cuenta preferida válida, `selectAccount`, `selectAccount` desde selector | `AccountSelectionRequired`, `SessionExpired`, `Unauthenticated` |
| `AccountSelectionRequired(user, accounts)` | `AccountSelectionScreen` | 2+ cuentas sin cuenta preferida guardada | `Authenticated` tras elegir |
| `SessionExpired` | `SessionExpiredScreen` | refresh definitivamente rechazado (401/`TOKEN_REUSE_DETECTED`) | `Unauthenticated` con `acknowledgeSessionExpiry()` |

Como `MainActivity` usa un `when (authState)` sobre el mismo `NavHostController` raíz,
al pasar a `Unauthenticated` el grafo autenticado completo sale del back stack: pulsar
"atrás" tras cerrar sesión no vuelve a pantallas privadas (verificado en emulador).

## Arranque (`bootstrap`)

1. `SecureTokenStorage` devuelve el refresh token desencriptado (o `null` → sigue `Unauthenticated` sin llamadas de red).
2. Se publica el snapshot cifrado (`restoreCached`) para pintar perfil/cuenta mientras se valida en red.
3. `POST auth/refresh` rota el token. Resultado:
   - éxito → `GET users/me` y `applyProfile` (una cuenta ⇒ `Authenticated`; varias ⇒ `AccountSelectionRequired`; snapshot de cuenta preferida si sigue existiendo).
   - error transitorio (red, 5xx) → se **mantiene** la sesión cacheada; la UI sigue operativa con el perfil guardado.
   - rechazo definitivo (401, `TOKEN_REUSE_DETECTED`, `SESSION_REVOKED`) → `clearSession(expired = true)` ⇒ `SessionExpired`, token borrado.

## Inicio de sesión

`POST auth/login` con email normalizado (`trim().lowercase()`).

- 200 → se guardan tokens (`applySession`), cuenta y snapshot; se elige automáticamente la
  única cuenta o la última usada si sigue disponible.
- 403 `EMAIL_NOT_VERIFIED` → `requireEmailVerification(email)` (guarda el email para poder
  verificar sin volver a pedirlo; borra cualquier access token previo).
- 401 `INVALID_CREDENTIALS` / 429 / 503 → error tipado en el ViewModel, traducido a ES/EN.
- Protección contra doble pulsación con `submitting` en el ViewModel; botones deshabilitados
  y estados de carga/vacío/error en cada pantalla.

## Registro y verificación de email

- `POST auth/register` envía `acceptTerms: true` (la casilla es obligatoria en UI) y
  `locale`/`timezone` del dispositivo. Respuesta 201 → directamente
  `EmailVerificationRequired` (no hay login implícito).
- `POST auth/verify-email` con código de 6 dígitos (TTL 15 min, 5 intentos en backend).
  Éxito → `Unauthenticated`; el usuario inicia sesión. Error de código → mensaje de reintento,
  botón "reenviar" (`POST auth/resend-verification`, limitado por rate limit).

## Recuperación de contraseña (3 pasos)

1. Email → `POST auth/forgot-password`. La respuesta es idéntica exista o no la cuenta
   (evita enumeración de usuarios).
2. Código de 6 dígitos + nueva contraseña → `POST auth/reset-password`.
3. Confirmación → vuelve al login. Todos los refresh tokens del usuario se revocan en backend.

## Cierre de sesión

- `POST auth/logout` (revoca la sesión actual) y luego `SessionManager.clearSession(false)`:
  token y snapshot cifrados se borran, scope vuelve a `LOCAL`, estado `Unauthenticated`.
- Si el backend falla, la sesión local se limpia igual (el refresh token se descarta en el
  dispositivo; el servidor lo expira por TTL).
- Diálogo de confirmación explicando que el historial local de SMS permanece en el equipo.

## 401 en curso: refresh single-flight

`TokenAuthenticator` (OkHttp):

- Solo actúa si la petición llevaba `Authorization: Bearer …`; nunca sobre `auth/refresh`.
- Máximo **un** reintento por llamada (`MAX_ATTEMPTS = 2`, cuenta también los `priorResponse`).
- `Mutex` compartido: si N peticiones reciben 401 a la vez, la primera refresca y las demás
  reutilizan el token nuevo (sin "tormenta de refresh", comprobado con peticiones concurrentes en pruebas).
- `409 REFRESH_RETRY` (ventana de gracia de rotación) → espera 400 ms y reintenta una vez.
- Error transitorio de red/5xx → devuelve `null`: la llamada falla con error de red, **la
  sesión no se cierra**.
- Rechazo definitivo → `markSessionExpired()` ⇒ `SessionExpired` y limpieza local.

## Errores y traducción

`core/network/auth/ApiResult` + `AppErrorCode` tipan el sobre de error del backend
(`statusCode/code/message/requestId`). `features/auth/AuthErrors.kt` mapea cada código a
mensajes ES/EN en `strings.xml` (`values/`, `values-es/`), con acción sugerida (reintentar,
verificar email, contactar soporte). La UI nunca muestra códigos crudos ni stack traces.

## Mapa de red (base `…/api/v1/`)

| Uso | Endpoints |
| --- | --- |
| Sesión | `auth/register`, `auth/verify-email`, `auth/resend-verification`, `auth/login`, `auth/refresh`, `auth/logout`, `auth/logout-all`, `auth/forgot-password`, `auth/reset-password`, `auth/sessions`, `auth/sessions/{id}` |
| Perfil | `users/me` (GET/PATCH), `users/me/change-password`, `users/me/change-email`, `users/me/verify-email-change` |
| Cuentas | `accounts`, `accounts/{id}`, `accounts/{id}/permissions`, `accounts/{id}/members*`, `accounts/{id}/invitations*`, `accounts/{id}/audit`, `invitations/accept` |

La URL base se toma de `gateway_settings.apiBaseUrl` en cada llamada
(`AuthApiProvider`), por lo que cambiar de servidor en Ajustes aplica de inmediato.

## Pruebas asociadas

`core/auth/SessionManagerTest` (9), `data/repository/AuthRepositoryTest` (14),
`core/network/auth/AuthInterceptorTest` (5), `core/network/auth/TokenAuthenticatorTest` (6),
`core/auth/SecureTokenStorageTest` (5), `features/auth/AuthValidationTest` (2).
