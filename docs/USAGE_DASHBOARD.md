# Usage Dashboard (Fase 07)

`features/usage/UsageScreen.kt` + `UsageViewModel.kt` consumen el módulo `usage` real.

## Datos

- **Totales** (`GET /usage/summary?period=day|month`): solicitudes, entregados, fallidos,
  desconocidos, segmentos del período.
- **Límites** (`GET /dashboard/features` + configuración de cuenta devuelta por el backend):
  diario, mensual, por mensaje, por API Key, ventana horaria y envío internacional.
- **Serie** (`GET /usage/timeseries`): agregación por día o semana.
- **Desglose** (`GET /usage/by-device|by-sim|by-api-key`).

## Gráfico

- Implementado en Compose Canvas (sin librerías de terceros, §15).
- Barras apiladas: entregado (primary) y fallido (error); escala sobre
  `max(delivered + failed, 1)`.
- Etiqueta la primera y la última ventana; leyenda con puntos de color.

## Costo estimado en COP (§16)

- `costo = segmentos × BuildConfig.SEGMENT_COST_COP`.
- `SEGMENT_COST_COP = 50` es una **tarifa de referencia local**, no un precio de operador.
- La UI lo declara explícitamente (`usage_cost_basis`, `usage_cost_note`) y formatea con
  `Locale("es","CO")`.
- No existe campo de precio en el backend; no se inventan tarifas por operador.

## Reglas

1. Los rangos se envían al servidor; el backend valida (no recorta en silencio).
2. Errores recuperables usan `InlineError` con reintento.
3. Un período sin datos muestra `EmptyState`, nunca barras ficticias.
4. El desglose sin nombre se muestra como `usage_unassigned`.