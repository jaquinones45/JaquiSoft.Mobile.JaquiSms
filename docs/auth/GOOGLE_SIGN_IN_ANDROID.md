# Google Sign-In en Android — JaquiSMS

Implementado con **Credential Manager** (`androidx.credentials` + `googleid`). No se usa
Firebase, ni Google Sign-In legado, ni WebView. El ID Token se canjea en el backend.

## Dependencias

`app/build.gradle.kts`:

```kotlin
implementation("androidx.credentials:credentials:1.3.0")
implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
```

## Configuración por flavor

```kotlin
buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"<web-client-id>\"")
```

- `dev`: vacío (el backend local entrega `serverClientId` en el challenge).
- `staging`/`prod`: el client ID web del proyecto correspondiente.

El APK **no** contiene secretos: el client ID web es público.

## Flujo en código

`features/auth/SocialAuthController.kt`:

1. `auth.googleChallenge(intent)` → `POST /auth/oauth/google/challenge`.
2. `buildGoogleRequest(challenge)`:
   ```kotlin
   GetGoogleIdOption.Builder()
       .setFilterByAuthorizedAccounts(false)
       .setServerClientId(clientId)   // challenge.serverClientId o BuildConfig
       .setNonce(challenge.nonce)
       .setAutoSelectEnabled(false)
       .build()
   ```
3. `CredentialManager.create(activity).getCredential(activity, request)`.
4. Se exige `CustomCredential` con `GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL`
   y se extrae `GoogleIdTokenCredential.createFrom(data).idToken`.
5. `auth.googleSignIn(challengeId, nonce, idToken)` → sesión, registro o error.

## Errores mapeados

| Excepción / situación | `AppErrorCode` |
| --- | --- |
| `GetCredentialCancellationException` | `OAUTH_CANCELLED` |
| `NoCredentialException` | `SOCIAL_NO_CREDENTIALS` |
| Sin client ID | `SOCIAL_AUTH_UNAVAILABLE` |
| Credencial no es ID Token | `SOCIAL_AUTH_FAILED` |
| Error del backend | Código tal cual (`OAUTH_NONCE_INVALID`, etc.) |

## Registro y vinculación

- `signInWithGoogle(activity, signUp=true)` usa `intent=SIGN_UP`; el backend decide si es
  login o registro.
- `linkGoogle(activity, currentPassword)` usa el endpoint de vinculación; si el usuario
  tiene contraseña local, la app pide reautenticación antes.

## Probar sin backend real

El challenge puede simularse en tests, pero el ID Token requiere Google Play Services y
una cuenta real. Sin credenciales configuradas, verificar al menos:

- El botón aparece solo si `GET /auth/providers` devuelve `google.enabled=true`.
- Cancelar el selector muestra `OAUTH_CANCELLED` y no crea sesión.
- El estado vuelve a `Idle` al reintentar.

## Problemas conocidos

- Emulador sin Play Services ⇒ `SOCIAL_NO_CREDENTIALS`/`SOCIAL_AUTH_FAILED`.
- `serverClientId` distinto entre app y backend ⇒ `OAUTH_TOKEN_INVALID` (audiencia).
- Nonce reutilizado ⇒ `OAUTH_NONCE_INVALID`; reiniciar el flujo genera uno nuevo.