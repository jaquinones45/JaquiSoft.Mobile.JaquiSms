# Aislamiento de dispositivo por cuenta (Android)

## Regla principal

Un dispositivo pertenece a una cuenta. Cambiar la cuenta activa **no** transfiere
el dispositivo ni sus credenciales.

## Mecánica

- `DeviceSessionManager` guarda credenciales bajo `device:<accountId>:*`.
- El vínculo en memoria incluye `accountId`; al cambiar la cuenta se intenta enlazar
  el dispositivo guardado de la **nueva** cuenta. Si no existe, el estado queda sin
  dispositivo.
- Al cerrar sesión (`AuthState.Unauthenticated` o `SessionExpired`) se ejecuta
  `clearAll()`: se borran las credenciales de dispositivo de todas las cuentas del
  usuario para que el siguiente usuario del teléfono no pueda reutilizarlas.
- Revocar el dispositivo actual también limpia el vínculo local
  (`unlinkLocally()`), además de invalidar sesiones en el backend.

## Lo que no ocurre

- No se restaura el acceso por `installationId` solo.
- No se comparte el Device ID entre cuentas.
- No se reutiliza un refresh token de otra cuenta.
- No se asigna automáticamente un dispositivo existente al cambiar de cuenta: el
  usuario debe registrar o recuperar credenciales explícitamente.

## Pruebas

`DeviceSessionManagerTest` cubre:

- enlace del dispositivo almacenado,
- re-enlace al cambiar de cuenta,
- no reutilización entre inquilinos,
- borrado total en logout,
- rotación de tokens,
- borrado de una sola cuenta (`clear` selectivo),
- aislamiento de credenciales entre cuentas.
