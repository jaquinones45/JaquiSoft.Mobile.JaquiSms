# Offline Experience (Fase 07)

## Detección

- `NetworkMonitor` expone conectividad; los ViewModels consultan `online` antes de llamar
  al backend.
- El WebSocket del gateway alimenta `ConnectionState` (CONNECTED / CONNECTING /
  RECONNECTING / ERROR / DISCONNECTED).

## Comportamiento por pantalla

- **Dashboard**: banner offline; los datos locales de Room siguen visibles; los remotos
  conservan el último valor consultado con indicación de error.
- **Historial**: pestaña local (Room) siempre disponible; la pestaña servidor requiere red
  y muestra `InlineError` con reintento.
- **Consumo**: `InlineError` con reintento; sin datos inventados.
- **Pendientes**: lista del servidor; cancelar requiere conexión y confirmación.
- **Envío local**: la cola Room + WorkManager procesa cuando hay red; no se envía SMS real
  en pruebas automatizadas.

## Reglas

1. Nunca se reintenta automáticamente un mensaje ambiguo, parcial o pendiente de
   confirmación (§57).
2. No hay reenvío remoto automático; el usuario decide.
3. Los estados offline son explícitos; no se muestran mocks.
4. Los tokens y claves no se guardan en estado de navegación ni en logs.