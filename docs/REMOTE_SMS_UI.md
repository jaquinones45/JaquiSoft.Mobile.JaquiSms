# Remote SMS UI

Pantallas: `features/remote/RemoteSmsScreen.kt` (lista/ajustes) y
`features/remote/RemoteSmsDetailScreen.kt` (detalle de trabajo).
ViewModels: `RemoteSmsViewModel.kt` (`RemoteSmsViewModel`, `RemoteSmsDetailViewModel`).

## Acceso

Ajustes → botón "Envíos remotos" → `Routes.REMOTE_SMS`. El detalle se abre como
`Routes.REMOTE_SMS_DETAIL` con `jobId` (URL-encoded).

## Pantalla principal

- **Estado de ejecución**: fila `StatusRow` con el primer motivo bloqueante (`remote_block_*`).
- **Autorización de ejecución remota**: switch explícito; por defecto desactivado.
- **Ventana de envío**: switch + editor de horas (`HourRangeEditor`, soporta cruce de medianoche).
- **Segmentos máximos**: selector acotado por el valor del servidor.
- **Ejecutar ahora / Sincronizar**: lanzan `processPending()` o `syncResults()` manualmente.
- **Eventos pendientes** y **última sincronización** para visibilidad offline.
- **Envío de prueba**: diálogo con número y texto y **advertencia explícita de envío real**; requiere
  dispositivo vinculado y confirmación. Nunca se ejecuta desde pruebas automatizadas.
- **Historial**: trabajos con estado y tono; al tocar, detalle.

## Detalle

- Estado, destinatario **enmascarado**, segmentos, fecha de creación y código de error.
- Partes con su estado individual.
- Eventos de resultado (append-only) para auditoría.

## Decisiones de UI

- No existe botón de reenvío para `UNKNOWN` ni para envíos parciales.
- Los textos están en `values/strings.xml` y `values-es/strings.xml`; los códigos de error se traducen
  vía `AppErrorCode.messageRes()` (`features/auth/AuthErrors.kt`).
- La pantalla nunca muestra el token de ejecución ni secretos de API Key.
