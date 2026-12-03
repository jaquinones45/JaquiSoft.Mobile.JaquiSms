# Almacenamiento seguro de tokens — Android

## Qué se guarda y dónde

| Dato | Ubicación | Vida |
| --- | --- | --- |
| Access token (JWT 15 min) | **Solo memoria** (`SessionManager.access`, `@Volatile`) | hasta refresh/logout/proceso muerto |
| Refresh token opaco | `SharedPreferences("jaquisms_secure")` cifrado AES/GCM con clave del Android Keystore | hasta logout, expiración o rechazo definitivo |
| Snapshot de sesión (usuario + cuentas + cuenta activa) | mismo almacén cifrado | se reescribe en cada cambio de perfil/cuenta, se borra al cerrar sesión |
| `activeAccountId` | mismo almacén cifrado | para restaurar la cuenta al reabrir |
| `installationId` (`install_<uuid>`) | `SharedPreferences("jaquisms_installation")` en claro (no es secreto) | permanente; nombra la sesión en el backend |

Nada de esto va a Room, a `Logcat`, a `BuildConfig` ni a backups: `allowBackup="false"`.

## SecureSecretStore

`core/security/SecureSecretStore`:

- Preferencias `jaquisms_secure`; cada valor es `Base64(iv[12] || ciphertext)`.
- Clave AES-256 generada en `AndroidKeyStore` con alias `jaquisms_secret_store`,
  `PURPOSE_ENCRYPT|DECRYPT`, `BLOCK_MODE_GCM`, `ENCRYPTION_PADDING_NONE`.
- La clave privada nunca sale del Keystore; el material cifrado en preferencias no sirve
  en otro dispositivo ni tras un wipe.
- `get()` devuelve `null` si el descifrado falla (`runCatching`): clave invalidada, backup
  restaurado o corrupción ⇒ la app trata al usuario como no autenticado, nunca da un error fatal.

## SecureTokenStorage

`core/auth/SecureTokenStorage` encapsula las claves:

- `auth_refresh_token`, `auth_cached_session`, `auth_active_account`.
- `clearSession()` borra las tres y **conserva** `installationId` (identifica la instalación
  en la lista de sesiones y evita colisiones de nombres de dispositivo).
- `SessionManager` es el único consumidor; la UI recibe solo `AuthState`/datos de dominio.

## Invalidación de clave

Si el Keystore invalida la clave (cambio de bloqueo de pantalla, restore de backup):

- `SecureSecretStore.get()` falla de forma controlada y devuelve `null`.
- `bootstrap()` sin refresh token ⇒ `Unauthenticated` sin llamadas de red.
- El usuario vuelve a iniciar sesión; el Keystore crea una clave nueva en el siguiente `put()`.

## Refresh y rotación

- El backend rota el refresh token en cada `auth/refresh` (opaco, TTL 30 días).
- El token anterior sigue aceptado durante la ventana de gracia (`REFRESH_ROTATION_GRACE_SECONDS`,
  60 s por defecto) devolviendo `409 REFRESH_RETRY`; el cliente espera 400 ms y reintenta una vez.
- Reutilización fuera de la ventana ⇒ `401 TOKEN_REUSE_DETECTED`: se revoca la familia completa
  y el dispositivo pasa a `SessionExpired` (token local eliminado).

## Reglas de desarrollo

- No imprimir tokens, códigos de verificación ni cuerpos de `auth/*` en logs. `Logcat` solo
  ve errores tipados sin credenciales.
- No añadir secretos a `BuildConfig`; el `WS_DIAGNOSTIC_TOKEN` de diagnóstico está vacío en release.
- Cualquier nueva credencial persistente debe pasar por `SecureSecretStore`, no por
  preferencias planas ni Room. Las credenciales de dispositivo usan
  `SecureDeviceTokenStorage` (fase 04). El secreto de una API Key no se persiste: vive solo
  en `ApiKeySecretStore` en memoria.

## Pruebas

`SecureTokenStorageTest` (Robolectric + Keystore de software para JVM): round trip,
persistencia entre instancias, borrado de sesión, estabilidad del `installationId` y
verificación de que el refresh token **no** aparece en claro en las preferencias.
