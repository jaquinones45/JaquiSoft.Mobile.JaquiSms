# Almacenamiento de tokens de dispositivo (Android)

## Componentes

| Clase | Responsabilidad |
| --- | --- |
| `SecureSecretStore` | Cifra/descifra con clave AES/GCM del Android Keystore. `keysWithPrefix` para borrado masivo. |
| `SecureDeviceTokenStorage` | Serializa `DeviceCredentials` por cuenta y los persiste cifrados. |
| `DeviceSessionManager` | Mantiene en memoria el vínculo activo (`deviceId`, `accountId`, tokens), rota tokens y borra todo al cerrar sesión. |
| `DeviceAuthRepository` | refresh/logout/me contra el backend usando el cliente de dispositivo. |
| `DeviceAuthInterceptor` | Añade `Authorization` solo en `/device/*` y `/device-auth/*`. |
| `DeviceTokenAuthenticator` | Renueva el access token ante 401 y reintenta una vez. |

## Separación estricta

- **User Token** y **Device Token** viven en almacenes distintos, con clientes HTTP
  distintos y rutas distintas.
- `/devices`, `/api-keys`, `/accounts`, `/members` usan solo User Token.
- `/device/*` y `/device-auth/*` usan solo Device Token.
- Un error de programación no puede filtrar una credencial a la otra ruta porque el
  interceptor decide por prefijo de URL.

## Ciclo de vida

1. Registro → se guardan credenciales con expiración calculada (`expiresIn`).
2. Uso normal → access en memoria; refresh cifrado.
3. 401 → `DeviceTokenAuthenticator` llama `/device-auth/refresh`, actualiza el
   almacén y reintenta una vez.
4. Reutilización detectada → se borran las credenciales del dispositivo.
5. Logout/expiración de usuario → `wasAuthenticated` dispara `clearAll()` y se
   eliminan las credenciales de **todas** las cuentas.

## Garantías

- Nunca se escribe un token en Room, DataStore no cifrado ni SharedPreferences.
- Nunca se registra en logs, ni se incluye en diagnósticos o exportaciones.
- El Device ID es público: copiarlo no concede acceso.
- Al cambiar de cuenta se enlaza solo el dispositivo de esa cuenta; el enlace de
  otra cuenta nunca se reutiliza.
