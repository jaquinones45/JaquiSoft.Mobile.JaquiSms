# UI de autenticación social — JaquiSMS

Pantallas y componentes agregados en la fase 09.1, en español e inglés, con tema claro y
oscuro del design system existente.

## Login y Registro

- Botones Google y GitHub bajo el botón principal, separados por
  `auth_social_divider` ("o continúa con").
- Solo se muestran si `GET /auth/providers` devuelve el proveedor con `enabled=true`.
- `SocialAuthButtons` (en `AuthComponents.kt`):
  - icono oficial 18 dp (`ic_google.xml` a color, `ic_github.xml` con tinte del tema);
  - spinner propio mientras el flujo está en curso;
  - `busy` deshabilita ambos botones.
- Mientras se espera el navegador (GitHub) se muestra `auth_social_continue_browser`.
- Errores con `FormError` y mensajes localizados
  (`error_oauth_expired`, `error_oauth_failed`, `error_social_no_accounts`, etc.).

## Completar registro social

`CompleteRegistrationScreen` (estado `AuthState.SocialRegistrationRequired`):

- Proveedor y correo del proveedor visibles; el correo queda bloqueado si está verificado.
- Sugerencias de nombre/apellido/avatar precargadas.
- Si el proveedor no aportó correo, se solicita y se valida el formato.
- Dos consentimientos obligatorios (términos y privacidad) con
  `auth_social_accept_required`.
- `POST /auth/oauth/complete-registration`; si el correo no estaba verificado, se pasa a
  la pantalla de verificación existente.
- "Volver al inicio de sesión" cancela el registro y limpia el token pendiente.

## Métodos de acceso (Ajustes → Seguridad)

`AccessMethodsScreen`:

- Sección "Correo y contraseña": correo, estado (`access_methods_password_configured` /
  `_missing`) y botón "Configurar contraseña" si no existe una.
- Una tarjeta por proveedor (Google, GitHub) con correo del proveedor, último inicio de
  sesión, chip `Linked`/`Not linked` y acción Vincular/Desvincular.
- Vincular:
  - con contraseña local ⇒ diálogo `access_methods_confirm_password_*` para reauth;
  - sin contraseña local ⇒ inicia el flujo directamente.
- Desvincular ⇒ diálogo de confirmación; el backend protege el último método.
- `awaitingBrowser` reutiliza el aviso de Custom Tabs.
- Si `linkingEnabled=false`, se muestra `access_methods_linking_disabled` y se deshabilitan
  las vinculaciones.

`PasswordSetupScreen`:

- Campos nueva contraseña + confirmación (mínimo 10, coincidencia).
- Si ya existe contraseña local: `password_setup_existing` y no permite sobrescribir.
- Éxito: `password_setup_success`.

## Navegación

- `Routes.ACCESS_METHODS = "access_methods"` y `Routes.PASSWORD_SETUP = "password_setup"`.
- Entrada desde `SecuritySessionsScreen` ("Métodos de acceso").
- Pantallas nuevas con `DetailScaffold` y `onBack` estándar.

## Estado compartido

`SocialAuthController` expone `SocialAuthStatus`:

```kotlin
Idle | InProgress(provider) | AwaitingBrowser(provider) | Error(code) | Linked(provider)
```

Login, Registro y Métodos de acceso observan el mismo flujo; al completarse, la sesión se
actualiza en `SessionManager` y `MainActivity` cambia de grafo automáticamente.

## Accesibilidad e i18n

- Todos los textos en `values/strings.xml` y `values-es/strings.xml` (≈55 nuevas claves).
- Iconos con `contentDescription` donde aportan contexto.
- Toques ≥ 48 dp (botones M3); contraste del design system existente.
- Spinners con texto de estado, no solo color.

## Limitaciones

- Las pantallas no se han recorrido en dispositivo/emulador (⏳); solo compilación,
  pruebas unitarias y lint.
- La UI de vinculación depende de que el backend tenga `AUTH_PROVIDER_LINKING_ENABLED=true`.