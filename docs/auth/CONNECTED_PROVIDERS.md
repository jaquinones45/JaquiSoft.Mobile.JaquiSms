# Proveedores conectados — JaquiSMS Android

Referencia de la pantalla **Ajustes → Seguridad → Métodos de acceso** y del estado que la
alimenta.

## Modelo de estado

`AccessMethodsViewModel` (`features/security/`):

```kotlin
data class AccessMethodsUiState(
    val loading: Boolean,
    val local: LocalAccessDto?,          // enabled, configured, email
    val linked: List<LinkedProviderDto>, // provider, status, providerEmail, linkedAt, lastLoginAt
    val enabled: Set<SocialProvider>,    // solo proveedores habilitados por flags
    val linkingEnabled: Boolean,
    val busy: SocialProvider?,
    val awaitingBrowser: Boolean,
    val error: AppErrorCode?,
    val notice: AccessNotice?,           // Linked / Unlinked
    val passwordPrompt: SocialProvider?,
    val unlinkTarget: SocialProvider?,
)
```

- `init` carga `GET /users/me/auth-providers` y `GET /auth/providers`, y observa
  `SocialAuthController.status`.
- `ON_RESUME` recarga para reflejar cambios hechos en el navegador.

## Operaciones

| Acción UI | ViewModel | API |
| --- | --- | --- |
| Cargar | `load()` | `GET /users/me/auth-providers` + `/auth/providers` |
| Vincular | `requestLink()` → prompt o `startLink()` | `POST /users/me/auth-providers/:provider/link` + flujo social |
| Desvincular | `requestUnlink()` → `confirmUnlink()` | `DELETE /users/me/auth-providers/:provider` |
| Configurar contraseña | navega a `PasswordSetupScreen` | `POST /users/me/password/setup` |

## Reglas de presentación

- `local.configured=true` ⇒ chip "Vinculado" y sin CTA de contraseña.
- `local.configured=false` y `local.enabled=true` ⇒ CTA "Configurar contraseña".
- Proveedor `ACTIVE` ⇒ chip verde + botón Desvincular.
- Proveedor ausente/`DISCONNECTED` ⇒ chip neutro + botón Vincular (si `linkingEnabled`).
- `busy` bloquea la tarjeta del proveedor afectado; `awaitingBrowser` muestra el aviso.

## Errores frecuentes en UI

| Código | Mensaje |
| --- | --- |
| `AUTH_REAUTH_REQUIRED` | Ingresa tu contraseña para continuar |
| `AUTH_LAST_METHOD_PROTECTION` | No puedes quitar tu único método de acceso |
| `AUTH_LINKING_DISABLED` | La vinculación está deshabilitada por el administrador |
| `AUTH_PROVIDER_DISABLED` | Proveedor no disponible |
| `AUTH_IDENTITY_ALREADY_LINKED` | Ese proveedor ya está vinculado |
| `AUTH_SOCIAL_ACCOUNT_CONFLICT` | Ese proveedor pertenece a otra cuenta |

## Contraseña local

- Usuarios sociales comienzan con `hasPassword=false`.
- `PasswordSetupViewModel` valida longitud ≥ 10 y coincidencia antes de llamar.
- Nunca reemplaza una contraseña existente sin reautenticación; el backend responde
  `AUTH_PASSWORD_ALREADY_CONFIGURED` y la UI muestra `password_setup_existing`.
- Tras configurarla, la pantalla de Métodos se recarga al volver (`ON_RESUME`).

## Seguridad de pantalla

La pantalla no muestra tokens ni identificadores internos del proveedor: solo correo,
estado y fechas. No se persiste nada localmente; todo viene del backend en cada carga.

## Pendiente

- Recorrido visual en dispositivo/emulador (⏳).
- Prueba de vinculación real con Google/GitHub (⏳).