# GitHub Sign-In en Android — JaquiSMS

GitHub usa **Authorization Code Flow + PKCE** en **Chrome Custom Tabs**. La app nunca ve
el `client_secret` ni el access token de GitHub; recibe un código de intercambio por App
Link y lo canjea contra el backend.

## Dependencia

```kotlin
implementation("androidx.browser:browser:1.8.0")
```

## Flujo

1. `returnChallenge = randomChallenge()` — 32 bytes `SecureRandom`, Base64 URL sin padding.
2. `auth.githubStart(intent, returnChallenge)` → `{ transactionId, authorizationUrl }`.
3. `pendingBrowsers[transactionId] = PendingBrowser(returnChallenge)` (memoria, una sesión).
4. `CustomTabsIntent.Builder().build().launchUrl(activity, Uri.parse(authorizationUrl))`.
   - Sin WebView.
   - La URL ya incluye `state` y `code_challenge` (los genera el backend).
5. GitHub redirige al backend; el backend redirige a
   `https://api.jaquisms.jaquisoft.com/auth/mobile/callback?code=...&tx=...&status=...`
   (ver `ANDROID_APP_LINKS.md`).
6. `MainActivity.onNewIntent` → `socialAuth.handleIncomingLink(intent.dataString)`.
7. El controlador valida esquema/host/ruta, busca el verifier por `tx`, lo elimina del map
   y llama `auth.exchangeGithub(code, tx, verifier)`.
8. Resultado: sesión, registro pendiente, `LINKED` o error.

## Manejo de errores del callback

| Callback | Resultado |
| --- | --- |
| `?error=OAUTH_CANCELLED&tx=...` | `SocialAuthStatus.Error(OAUTH_CANCELLED)` |
| Sin `code` o sin `tx` | `OAUTH_STATE_INVALID` |
| `tx` sin verifier local | `OAUTH_STATE_INVALID` (transacción de otro proceso/replay) |
| Host o ruta ajenos | Se ignora silenciosamente |

## Estado "esperando navegador"

Mientras el usuario está en Custom Tabs, la UI muestra `auth_social_continue_browser`.
Al volver con el App Link, el estado pasa a `InProgress` y luego a sesión/error.

## Vinculación

`linkGithub(activity, currentPassword)` usa
`POST /users/me/auth-providers/github/link` con `returnChallenge`; el resto del flujo es
idéntico.

## Pruebas locales

- `SocialAuthControllerTest` cubre el parseo del callback sin red.
- El flujo completo con GitHub real queda ⏳ (requiere OAuth App registrada).
- Para probar el retorno sin GitHub, abrir el App Link manualmente:

  ```bash
  adb shell am start -a android.intent.action.VIEW \
    -d "https://api.jaquisms.jaquisoft.com/auth/mobile/callback?error=OAUTH_CANCELLED&tx=demo"
  ```

  Debe mostrar el error tipado y no crear sesión.

## Problemas conocidos

- **No vuelve a la app**: App Link sin verificar; ver `ANDROID_APP_LINKS.md`.
- **`OAUTH_STATE_INVALID` tras volver**: la transacción expiró (600 s) o la app fue
  reiniciada (el verifier vive en memoria). Reiniciar el flujo.
- **Custom Tabs no abre**: dispositivo sin navegador compatible; instalar Chrome o un
  navegador con soporte Custom Tabs.