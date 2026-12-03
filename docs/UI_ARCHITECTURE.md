# UI Architecture (Fase 07)

## Capas

```text
UI Compose (features/*)
  └─ ViewModel Hilt + StateFlow
       └─ Repositorios (data/repository)
            ├─ Retrofit (core/network)
            ├─ Room (core/database)
            └─ DataStore (SettingsRepository)
```

- Cada pantalla tiene su `ViewModel` con un único `data class <Feature>UiState`.
- Los ViewModels exponen `StateFlow` y nunca acceden a Android UI directamente.
- Las pantallas observan con `collectAsStateWithLifecycle()`.
- Toda llamada de red pasa por `apiCall(json) { ... }` y devuelve
  `ApiResult.Success` o `ApiResult.Failure(AppError(code, message, httpStatus, retryable))`.

## Estados de UI (§40)

Todo listado/detalle modela explícitamente: `loading`, `refreshing`, datos, `error`
recuperable, `notice`/aviso y vacío. No se muestran pantallas ficticias ni datos de ejemplo
en producción.

## Características transversales

- **Sesión**: `SessionManager` (token cifrado, cuenta activa, rol). Los 401 disparan
  `SessionExpiredScreen` y limpieza de tokens.
- **Cuenta activa**: cada request administrativo lleva `X-Account-Id`; los API Keys solo
  viajan por `X-API-Key` en el backend.
- **Offline**: `NetworkMonitor` + cola Room; los banners informan que los datos pueden
  estar desactualizados.
- **Tiempo real**: WebSocket del gateway alimenta estado de conexión, trabajos y dashboard.
- **i18n**: textos en `values/` y `values-es/`; fechas con `TimeFormat`.

## Módulos de features

`accounts, auth, consent, dashboard, devices, diagnostics, gateway, history, integrations,
onboarding, pending, profile, remote, sessions, settings, sms, splash, usage`.

## Reglas de calidad

1. Sin lógica de negocio en composables.
2. Sin secretos en estado navegable ni en SavedStateHandle.
3. Los filtros de listas se guardan en `SavedStateHandle` (nunca tokens).
4. Las acciones sensibles (rotar/revocar clave, cancelar mensaje, cerrar sesiones) siempre
   pasan por diálogo de confirmación.