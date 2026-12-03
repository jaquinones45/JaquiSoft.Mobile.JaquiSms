# Limitaciones de segundo plano en Android

## Comportamiento real del sistema

- Desde Android 8, los servicios en segundo plano tienen límites estrictos.
- Android 14+ limita los servicios `dataSync` a un tiempo máximo por sesión;
  al excederse, el sistema invoca `onTimeout`.
- Muchos fabricantes (Xiaomi, Huawei, Samsung, Oppo, Vivo) aplican políticas
  adicionales de ahorro de energía.

## Qué hace JaquiSMS

- Usa un **foreground service** `dataSync` con notificación persistente
  mientras el gateway está activo.
- `onTimeout` detiene el servicio de forma ordenada y marca el gateway como
  deshabilitado en ajustes, sin crashear.
- WorkManager reintenta tareas de recuperación cuando el sistema lo permite.
- El gateway **no se reinicia automáticamente tras un reboot**: el receptor
  `BOOT_COMPLETED` está deshabilitado por diseño y no hay opt-in en la UI.

## Qué no garantiza

- Entrega instantánea de trabajos con la app cerrada o el teléfono dormido.
- Supervivencia a la muerte del proceso por el fabricante.
- Ejecución continua indefinida: el usuario debe abrir la app y mantener el
  gateway activo cuando necesite disponibilidad.

## Recomendaciones al usuario

1. Mantener la notificación del gateway visible.
2. Abrir la app periódicamente para renovar el servicio.
3. Desactivar la optimización de batería para JaquiSMS.
4. Mantener el teléfono cargado y con red estable.
5. Evitar “limpiadores” de memoria que matan servicios.

## Diseño consecuente

- Los trabajos son idempotentes y con expiración; si el dispositivo no está
  disponible, el mensaje espera o expira, nunca se duplica.
- El backend no depende de que el dispositivo esté siempre en línea.
- Los callbacks se reconcilian al reconectar.

## Pruebas

- Pérdida y reconexión de WebSocket: automatizada.
- `onTimeout`: verificado por compilación; ⏳ prueba física en Android 14/15.
- Estabilidad prolongada: ver `ANDROID_STABILITY_TESTS.md`.