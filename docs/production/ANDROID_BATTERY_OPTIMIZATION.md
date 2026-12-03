# Optimización de batería

## Por qué importa

Android puede suspender la app en segundo plano; si el gateway se suspende, el
dispositivo deja de reclamar trabajos. La app ofrece un camino explícito para
que el usuario desactive la optimización, sin intentar evadir el sistema.

## Detección

`DiagnosticsScreen` muestra `batteryOptimized`:

- `true` → “Optimizada (puede suspenderse)” en tono de advertencia.
- `false` → “Sin restricción” en tono correcto.
- `null` → desconocido.

## Acción del usuario

Desde ajustes/diagnóstico la app abre el diálogo del sistema
(`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) para el paquete actual. La
decisión es del usuario y queda registrada por Android.

Alternativa manual: Ajustes → Batería → Sin restricciones → JaquiSMS.

## Recomendaciones por fabricante

| Fabricante | Ruta típica |
|---|---|
| Xiaomi/POCO | Ajustes → Batería → Sin restricciones; Autostart |
| Samsung | Ajustes → Batería → Límites de uso → Apps que nunca se suspenden |
| Huawei | Ajustes → Batería → Inicio de apps → Administrar manualmente |
| Oppo/Realme | Ajustes → Batería → Optimización → JaquiSMS |
| Vivo | Ajustes → Batería → Administración en segundo plano |

Estas rutas cambian entre versiones; el documento es orientativo.

## Qué no hacer

- No solicitar permisos de “device owner” ni privileged.
- No usar alarmas exactas para forzar ejecución continua.
- No emplear trucos para burlar Doze.

## Verificación

1. Activar gateway y enviar un SMS de prueba desde el panel.
2. Bloquear el teléfono 10–15 minutos.
3. Enviar otro SMS; confirmar reclamo y entrega.
4. Revisar diagnóstico y estado de batería.

Resultado físico: ⏳ pendiente en dispositivos reales.