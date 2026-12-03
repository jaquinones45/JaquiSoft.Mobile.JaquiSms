# Ejecución en segundo plano en Android — evaluación técnica (fase 01)

> Estado: **investigación original de la fase 01**. El gateway persistente ya se implementó
> en la fase 05 (prompt 05); ver la sección "Actualización — fase 05" al final, que contrasta
> esta evaluación con lo construido. Las pruebas físicas siguen pendientes.

## Pregunta

¿Cómo puede JaquiSMS mantener una conexión con el backend para recibir solicitudes de envío sin incumplir las restricciones de Android ni del operador?

## Restricciones identificadas

- **Doze**: con el dispositivo inactivo, Android difiere trabajos, alarmas y red. Los sockets TCP pueden seguir abiertos un tiempo, pero no hay garantía de entrega inmediata ni de mantenimiento.
- **App Standby / App Standby Buckets**: la frecuencia de ejecución en segundo plano depende del uso; apps poco usadas reciben menos ventanas.
- **Límites de Foreground Services (FGS)**:
  - Android 12+ limita el arranque de FGS desde segundo plano.
  - Android 14 exige declarar un **tipo** de FGS y el permiso correspondiente.
  - Android 15 añade límites de tiempo para `dataSync` (aprox. 6 h por 24 h) y restringe el arranque desde `BOOT_COMPLETED` para ciertos tipos.
- **`dataSync`**: pensado para sincronización; sujeto a cuota temporal. Un socket permanente no encaja bien en su intención.
- **`remoteMessaging`** (Android 14+): orientado a continuar tareas de mensajería entre dispositivos del usuario (p. ej. cambio de dispositivo). **No** parece el tipo correcto para un gateway SMS hacia un backend; usarlo sin correspondencia real con el caso de uso sería un uso indebido.
- **`connectedDevice`**: requiere interacción con dispositivos externos; podría ser defendible si el backend se considera un dispositivo conectado, pero debe justificarse y validarse (política de Play incluida).
- **`specialUse`**: requiere justificación en Play Console; subjecto a revisión.
- **Reinicio del dispositivo**: `BOOT_COMPLETED` permite relanzar trabajo, pero no garantiza un FGS duradero ni la reconexión inmediata.
- **Detención forzada (force-stop)**: bloquea la app hasta que el usuario la abra de nuevo; ningún mecanismo legítimo puede saltarse esto.
- **Fabricantes**: Xiaomi/MIUI, Huawei/EMUI, Samsung, Oppo/ColorOS, vivo y otros aplican políticas adicionales de ahorro de energía y "autostart". Requieren pruebas y guía al usuario; no se debe prometer funcionamiento permanente.
- **Sin FCM**: el prompt prohíbe Firebase/FCM, por lo que no hay "push" que despierte la app de forma fiable. La reconexión debe ser autoiniciada por la app.

## Alternativas evaluadas

| Alternativa | Ventajas | Limitaciones | Veredicto |
| --- | --- | --- | --- |
| WebSocket permanente en FGS | Latencia baja | Requiere tipo de FGS válido, notificación persistente, consumo; OEM pueden matarlo | Base recomendada **solo** con gateway activado explícitamente |
| WebSocket solo en primer plano | Sin riesgo de política | No sirve como gateway real | Correcto para fase 01 (diagnóstico) |
| WorkManager periódico | Sobrevive a Doze con flexibilidad | Mínimo 15 min (periódico), sin tiempo real | Bueno para reintentos, limpieza y "recoger pendientes" |
| Alarmas exactas | Precisión | `SCHEDULE_EXACT_ALARM` restringido y políticas estrictas | No recomendado para este caso |
| Servidor HTTP en el teléfono | Sin conexión saliente | IP pública, NAT, seguridad, batería | **Descartado** por el prompt |
| FCM | Despierta la app | Prohibido | **Descartado** |

## Estrategia recomendada (fase posterior)

1. **Gateway opt-in**: el usuario activa explícitamente el gateway. Sin activación, no hay servicio persistente.
2. **Foreground Service con tipo justificable** (`connectedDevice` o `specialUse`, a decidir con validación legal/Play) y notificación permanente clara. Declarar solo el tipo que corresponda al uso real.
3. **WebSocket con reconexión** exponencial + jitter, heartbeat y reanudación al recuperar red (`ConnectivityManager.NetworkCallback`).
4. **WorkManager** como red de seguridad: recoger comandos pendientes vía REST al reconectar y reintentar envíos inciertos **solo** si no hay riesgo de duplicado (idempotencia en backend).
5. **Sin reintentos ciegos**: ante incertidumbre de envío/entrega, marcar `UNKNOWN` y no reenviar automáticamente.
6. **Solicitud de exclusión de optimización de batería** solo desde una acción del usuario, explicando el motivo (nunca silenciosa).
7. **Guía por fabricante** en Ajustes (pasos para autostart/ahorro de energía), sin prometer estabilidad total.
8. **Reinicio**: `BOOT_COMPLETED` solo si el gateway estaba activo; respetar restricciones de Android 14/15.

## Comportamiento esperado

- Primer plano: diagnóstico conectado; estado visible en Dashboard/Diagnóstico.
- Segundo plano con gateway activo: FGS + notificación; reconexión tras pérdida de red; latencia variable según Doze/OEM.
- Doze profundo: la entrega puede retrasarse; no se garantiza inmediatez.
- Force-stop o cierre por el usuario: sin actividad hasta reapertura.
- Reinicio: reanudación best-effort si el gateway estaba activo.

## Matriz de compatibilidad (a validar físicamente)

| Escenario | Esperado | Estado |
| --- | --- | --- |
| Android 8–11, pantalla apagada, sin optimización | Socket estable con FGS | Pendiente de prueba |
| Android 12–13, Doze | Retrasos; reconexión al despertar | Pendiente |
| Android 14, FGS type + permiso | Servicio válido; revisar límites | Pendiente |
| Android 15, límites dataSync | Evitar dataSync para socket permanente | Pendiente |
| Xiaomi/Huawei/Oppo/vivo | Posible muerte del servicio; requiere guía | Pendiente |
| Reinicio del dispositivo | Reanudación si estaba activo | Pendiente |
| Force-stop | Sin reanudación automática (por diseño) | Pendiente |

## Pruebas físicas necesarias

1. 24 h con gateway activo en al menos 3 fabricantes distintos.
2. Doze real (sin cargador, quieto) y recuperación al desbloquear.
3. Cambio Wi-Fi ↔ datos móviles y modo avión.
4. Reinicio del dispositivo con gateway activo.
5. Force-stop manual y reapertura.
6. Consumo de batería con notificación persistente durante 8 h.
7. Comportamiento en Android 14/15 con el tipo de FGS elegido.
8. Envío desde backend con la app en segundo plano y verificación de latencia.

## Conclusión

No se asume que un WebSocket pueda permanecer conectado indefinidamente. La fase 01 implementa solo diagnóstico en primer plano; el gateway persistente requiere FGS correctamente tipado, reconexión robusta, WorkManager como respaldo y validación física por fabricante.
## Actualización — fase 05 (28 nov 2026)

La fase 05 implementó el gateway persistente opt-in sobre este análisis, sin cambiar sus
conclusiones. Contraste con la estrategia recomendada:

| Recomendación (fase 01) | Implementado en fase 05 |
| --- | --- |
| Gateway opt-in explícito | Interruptor en Dashboard y en Estado del gateway; sin activación no hay servicio |
| FGS con tipo justificable y notificación permanente | `GatewayService` con `foregroundServiceType="dataSync"`, canal `jaquisms_gateway`, notificación continua con solo el estado |
| WebSocket con reconexión + heartbeat | Reconexión exponencial con jitter (1 s…60 s), heartbeat `connection:ping`, reanudación al recuperar red |
| WorkManager como red de seguridad | `GatewayRecoveryWorker` arranca el servicio solo si el gateway fue activado manualmente, la cuenta online lo permite y el sistema autoriza FGS; sin encadenar trabajos |
| Sin reintentos ciegos | No hay reenvío automático; la incertidumbre se marca `UNKNOWN` |
| Exclusión de batería solo desde acción del usuario | No se solicita automáticamente; la guía por fabricante queda documentada (`BATTERY_RESTRICTIONS.md`) |
| Reinicio best-effort | `BootReceiver` **deshabilitado por defecto** (`android:enabled="false"`); el reinicio no se promete |
| Guía por fabricante | `BATTERY_RESTRICTIONS.md` y avisos en la pantalla de estado |

Desviaciones conscientes y pendientes:

- **`dataSync`**: el servicio sincroniza estado/configuración con el backend, pero Android 15
  limita `dataSync` a ~6 h por 24 h en segundo plano. Es una decisión provisional; antes de
  producción debe revisarse el tipo (o el alcance del gateway) con validación legal/Play.
- **`START_NOT_STICKY`**: no se usa como garantía de recuperación; tras muerte del proceso el
  estado queda `STOPPED` y la recuperación es best-effort y visible.
- **Sin FCM ni push**: la reconexión es siempre saliente e iniciada por la app.
- **Pruebas físicas**: ninguna de las pruebas de la matriz de este documento se ha ejecutado
  todavía; no se declaran resultados. Ver `PHYSICAL_DEVICE_TEST_PLAN.md`.
- **`RECEIVE_BOOT_COMPLETED`**: el permiso está declarado para permitir el opt-in futuro, pero
  el receptor está deshabilitado y la fase 05 no ofrece UI para habilitarlo.

El detalle de servicio, reconexión, WorkManager y estados está en `FOREGROUND_SERVICE.md`,
`RECONNECTION_STRATEGY.md`, `WORKMANAGER_RECOVERY.md` y `GATEWAY_STATE_MACHINE.md`.
