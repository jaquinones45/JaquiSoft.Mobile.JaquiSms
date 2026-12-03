# Flujo de registro de dispositivo (Android)

## Pantallas

1. **Registrar dispositivo** (`features/devices/DeviceRegistrationScreen`).
   Muestra nombre editable, cuenta propietaria, fabricante, modelo, versión de
   Android, capacidad SMS, permisos y SIMs detectadas. Botón único
   **Registrar este celular**.
2. **Éxito**: "Tu dispositivo está registrado". Acciones: copiar Device ID,
   crear primera API Key, ir al dashboard. El aviso aclara que el **gateway remoto
   sigue pendiente de habilitación**; nunca se afirma que el envío remoto funciona.
3. **Mis dispositivos** (`DevicesScreen`): búsqueda, filtros (estado, conexión),
   indicador de dispositivo actual, acciones detalle/pausar/reanudar/renombrar/revocar.
4. **Detalle** (`DeviceDetailScreen`): información general, estado (incluye motor
   SMS local), permisos, SIMs, límites/países/segmentos, API Keys autorizadas y
   acciones. Nunca muestra tokens de dispositivo.

## ViewModels

- `DeviceRegistrationViewModel` precarga `Build.MANUFACTURER/MODEL/VERSION.RELEASE`,
  `SDK_INT`, `BuildConfig.VERSION_NAME`, permisos SMS/telefonía y SIMs.
- `DevicesViewModel` lista, filtra y opera; `DeviceDetailViewModel` carga detalle,
  SIMs y claves; recibe `deviceId` por `SavedStateHandle`.
- `DeviceContextManager` centraliza el vínculo actual, capacidades y SIMs.

## Repositorio y credenciales

`DeviceRegistrationRepository.register(name)`:

1. Exige cuenta activa (`UNAUTHENTICATED` si no hay).
2. Construye `RegisterDeviceRequest(installationId = session.installationId(), ...)`.
3. Llama `DeviceRepository.register`.
4. Si `credentialsIssued`, cifra `accessToken`/`refreshToken` en
   `DeviceSessionManager` con namespace `device:<accountId>`.

`recover(deviceId)` es explícito (solo desde el detalle) y `unlinkLocally()` limpia
el vínculo al revocar. **Nunca** se restaura acceso solo por `installationId`.

## Reglas de producto

- Registrar no activa el envío remoto ni el gateway en segundo plano.
- Pausar/reanudar no borra credenciales; revocar sí (y además desvincula si es el
  dispositivo actual).
- Cambiar de cuenta no transfiere el dispositivo: cada cuenta debe registrar y
  enlazar el suyo.
- No se solicitan permisos `READ_SMS` ni `RECEIVE_SMS`.
