# Cambio de cuenta y contexto multitenant — Android

## Modelo

Un usuario puede pertenecer a varias cuentas (organizaciones) con un rol por cuenta:

| Rol | Permisos (cliente y servidor) |
| --- | --- |
| `OWNER` | todos, incluido `owners:manage` (transferir/eliminar propietarios) |
| `ADMIN` | cuentas, miembros, dispositivos, API keys, SMS, historial, uso, webhooks, auditoría — sin `owners:manage` |
| `OPERATOR` | `account:view`, `devices:view`, `sms:send`, `history:view`, `usage:view` |
| `VIEWER` | solo lectura: `account:view`, `devices:view`, `history:view`, `usage:view` |

El cliente replica `ROLE_PERMISSIONS` (`core/auth/AuthModels.kt`) solo para ocultar/
deshabilitar UI. **La autorización real es del servidor** en cada petición
(`JwtAuthGuard → AccountContextGuard → GlobalRolesGuard → PermissionsGuard`); el
`AccountContextManager` documenta esa distinción.

## Fuente de verdad

- `SessionManager.activeAccount()` / `activeAccountId()` / `permissions()` / `can(X)`.
- `AccountContextManager` expone el mismo contexto a ViewModels y repositorios
  (`switchTo`, `accountId`, `scopeKey`, `can`).
- El scope del historial local se deriva automáticamente: con cuenta activa `ACC:<id>`,
  solo usuario `USR:<id>`, sin sesión `LOCAL` (ver `LOCAL_DATA_ISOLATION.md`).

## Selección al iniciar sesión

`SessionManager.applySession`:

1. una sola cuenta → se activa automáticamente;
2. varias cuentas → se restaura `activeAccountId` si el usuario sigue siendo miembro;
3. varias cuentas y sin preferencia válida → `AccountSelectionRequired` con pantalla
   dedicada (no se entra al dashboard sin cuenta).

## Cambio en caliente

1. El usuario abre el selector (Ajustes → "Account", o la hoja de selección).
2. `SessionManager.selectAccount(id)` valida que la cuenta esté en la lista local, la persiste
   cifrada, recalcula scope (`ACC:<id>`) y emite `Authenticated` con la nueva cuenta activa.
3. Los `Flow` de `SmsRepository` cambian de scope: el historial se re-emite con las filas de
   la nueva cuenta. Los trabajos de SMS pendientes se pausan y no se reasignan.
4. La siguiente petición HTTP lleva `X-Account-Id: <id>` (`AuthInterceptor`). El backend
   exige que coincida con el `:accountId` de la ruta; discrepancia ⇒ `403 ACCOUNT_ACCESS_DENIED`.

Cambiar de cuenta **no** vuelve a pedir credenciales: es un cambio de contexto dentro de la
misma sesión. El servidor revalida la membresía en cada llamada, por lo que perder el acceso
en otro dispositivo provoca `403` y la UI lo muestra con opción de volver al selector.

## Inicio y cierre de sesión

- Tras login/refresh, `users/me` devuelve el usuario y sus cuentas; el snapshot cifrado
  permite pintar el contexto sin red al reabrir la app.
- Logout borra tokens, snapshot y cuenta activa; el scope vuelve a `LOCAL`. Otro usuario que
  inicie sesión en el mismo teléfono empieza en su `USR:`/`ACC:` sin ver datos del anterior.

## Invitaciones

`POST invitations/accept` con el código del correo. Tras aceptar, el repositorio refresca el
perfil (`users/me`) y activa la nueva cuenta; la pantalla de invitaciones muestra estado,
rol y caducidad. `AcceptInvitation` de una cuenta ajena o código expirado devuelve error
tipado y no altera el contexto.

## Rol y membresías (UI)

- **Members**: lista con rol/estado; cambiar rol (`PATCH …/members/{id}`) y eliminar miembro
  requieren `members:manage`; las acciones sobre `OWNER` requieren `owners:manage` y el
  backend impide dejar una cuenta sin propietario.
- **Invitations**: crear/reenviar/revocar (`members:manage`), con expiración de 72 h.
- **Organization settings**: nombre, país por defecto, zona horaria, idioma (`account:update`).
- **Security & sessions**: sesiones activas y revocación (`auth/sessions`), cambio de
  contraseña/email.
- **Audit**: últimas acciones de la cuenta (`audit:view`), mostradas con estados de carga/vacío/error.

## Pruebas

`SessionManagerTest` (selección automática, preferencia persistida, cambio de scope,
permisos por rol), `AuthRepositoryTest` (aceptar invitación activa la cuenta nueva),
`AuthInterceptorTest` (`X-Account-Id` por ruta), `SmsRepositoryTest` (aislamiento por scope).
Escenario API real: de/nominación cruzada entre cuentas, matriz de permisos por rol y auditoría
en `scripts/phase03-live-scenario.mjs` (20/20 pasos).
