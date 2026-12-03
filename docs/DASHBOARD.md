# Dashboard (Fase 07)

`features/dashboard/` — pantalla principal con datos reales del backend y diagnóstico local.

## Secciones

1. **Resumen del servidor** (`GET /dashboard/summary`)
   - 6 métricas: solicitudes, entregados, pendientes, fallidos, segmentos y tasa de entrega.
   - La tasa de entrega muestra su denominador: `delivered / (delivered + failed)`.
2. **Consumo de hoy / mes** (`GET /usage/summary?period=day|month`).
3. **Dispositivos del servidor** (`GET /dashboard/devices`) — estado ACTIVE/PAUSED,
   autorización de gateway, última actividad.
4. **Actividad reciente** (`GET /dashboard/activity?limit=8`) — destinatarios enmascarados,
   cada fila navega al detalle del mensaje.
5. **Estado local** — cuenta, gateway, motor SMS, permisos, SIM, API Keys, WebSocket.
6. **Estadísticas locales de Room** — historial del dispositivo.
7. **Accesos rápidos** — consumo, pendientes, envío local, historial, ajustes, diagnóstico.

## Comportamiento offline (§37)

- Si no hay red, se muestra el banner `dashboard_offline` y se conservan los datos locales.
- Los errores del servidor se muestran con `InlineError` y botón **Reintentar**.
- Nunca se presenta un mockup como dato real: si el backend no responde, se ve el estado
  de error explícito.

## Definiciones de métricas (§14)

- **Solicitudes**: mensajes aceptados por el backend en el rango.
- **Entregados/Fallidos/Pendientes**: por estado final o vigente.
- **Segmentos**: suma de segmentos estimados de los mensajes aceptados.
- **Tasa de entrega**: `delivered / (delivered + failed)` × 100; no incluye pendientes.
- **Desconocidos**: estado `UNKNOWN`; jamás se reenvían automáticamente.

## ViewModel

`DashboardViewModel.refresh()` combina datos locales (Room, SIM, permisos, API Keys) y
remotos (`summary`, `devices`, `activity`, `features`) solo cuando hay conexión.