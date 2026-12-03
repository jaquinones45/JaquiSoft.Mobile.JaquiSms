# Informe — Fase 05 · Gateway autenticado, Foreground Service y recuperación (Android)

Fecha: 28 nov 2026 · Proyecto: `JaquiSoft.Mobile.JaquiSMS` · Numeración del encargo: Prompt 05.

> Informe backend: [`../../JaquiSoft.Api.JaquiSMS/docs/PHASE_05_REPORT.md`](../../JaquiSoft.Api.JaquiSMS/docs/PHASE_05_REPORT.md).
> El envío remoto real de SMS **no** se implementa en esta fase; la app solo se conecta,
> informa estado y ejecuta comandos administrativos de la allow-list.

## 1. Alcance entregado

- Transporte WebSocket de dispositivo autenticado (`DeviceGatewaySocket`) con derivación
  `https → wss`, cabecera `Authorization: Bearer` (nunca query), token de dispositivo y
  reconexión exponencial con jitter.
- Máquina de estados del gateway (`GatewayState`) y `GatewayManager` como orquestador único:
  conexión, hello/welcome/ready, heartbeat, configuración, comandos, pausa/reanudación/
  revocación, diagnóstico y persistencia de estado.
- `GatewayService` en primer plano (`foregroundServiceType="dataSync"`, notificación continua
  `jaquisms_gateway`) con arranque/parada solo desde intención del usuario.
- `GatewayRecoveryWorker` (WorkManager + Hilt) como red de seguridad **sin** mantener el
  WebSocket desde el worker.
- Persistencia Room v4: cinco tablas de gateway + `MIGRATION_3_4`, retención de 30 días para
  eventos de conexión (los heartbeats no se guardan históricamente).
- Pantalla **Estado del gateway**, interruptor en Dashboard/Ajustes, diagnóstico subible al
  backend y botón de prueba de conexión en Integraciones.
- Pruebas unitarias y compilación verificadas en este equipo; sin pruebas físicas.

## 2. Transporte y protocolo

- `DeviceGatewaySocket` sobre OkHttp: URL derivada de la URL base (`https→wss`, `http→ws` en
  desarrollo), rechazo de esquemas no soportados, sin credenciales en la URL.
- Token en cabecera `Authorization: Bearer <access de dispositivo>`; el refresh lo aporta
  `DeviceSessionManager` (single-flight). No se envía Device Refresh Token por el socket.
- Sobre `{version,type,id,timestamp,correlationId?,payload}` con `id` UUID generado localmente;
  `GatewayProtocol.kt` replica la allow-list de eventos y los códigos de cierre del backend.
- Estados de cliente: `device.hello`, `device.ready`, `device.heartbeat`, `device.status`,
  `device.capabilities.updated`, `device.sims.updated`, `device.config.applied`,
  `device.command.ack`, `device.command.result`, `device.disconnecting`.
- Eventos de SMS (`sms.job.*`) no se envían: el envío remoto está fuera de alcance y el
  backend los rechaza como no soportados.
- El estado del gateway nunca se muestra como `ONLINE` sin evidencia de conexión reciente;
  `READY` se alcanza tras welcome + status aceptado.

## 3. Máquina de estados

`IDLE`, `WAITING_LINK`, `PERMISSION_REQUIRED`, `NETWORK_UNAVAILABLE`, `CONNECTING`,
`AUTHENTICATING`, `HANDSHAKING`, `CONNECTED`, `READY`, `DEGRADED`, `RECONNECTING`, `STOPPING`,
`STOPPED`, `REVOKED`, `ERROR`. Transiciones centralizadas en `GatewayManager.transition`,
persistidas en `gateway_runtime_state` (fila única) y publicadas como `StateFlow`.

- El gateway solo se activa con `manualEnabled=true` y vínculo de dispositivo + `SEND_SMS`.
- Una pausa administrativa (`server.device.paused`) detiene el transporte pero conserva
  `manualEnabled`; reanudar reconecta.
- `server.device.revoked` limpia el vínculo y deja `REVOKED`; una configuración remota nunca
  reactiva un gateway detenido manualmente.
- `ERROR` se reserva para fallos no recuperables; la reconexión normal usa `RECONNECTING`.

## 4. Reconexión

- Backoff exponencial con jitter: base 1 s, tope 60 s, reset al alcanzar `READY`.
- Heartbeat de aplicación cada intervalo indicado por el servidor (30 s por defecto) con
  detección de silencio; `server.heartbeat.ack` actualiza `lastHeartbeatAt`.
- `ConnectivityManager.NetworkCallback` cancela la espera y reintenta al recuperar red; sin
  red el estado es `NETWORK_UNAVAILABLE` (sin bucles de socket).
- Guardas de generación: callbacks de sockets obsoletos se ignoran; nunca hay dos transportes
  activos.
- Cierres: `4401` fuerza refresh del access de dispositivo; `4403` revoca; `4409` indica
  reemplazo por otra conexión; `4429`/`4413`/`4408` se tratan como reconexión con espera.

## 5. Foreground Service

- `GatewayService` inicia con `startForeground` inmediato (notificación `CONNECTING`) y
  devuelve `START_NOT_STICKY`; no se apoya en reinicios pegajosos.
- Notificación persistente de importancia baja: solo estado, sin tokens, números ni contenido;
  acción de parada que ejecuta `setManualEnabled(false)` y detiene el servicio.
- Arranque solo desde UI (interruptor) o desde `GatewayRecoveryWorker` cuando el sistema lo
  permite; se captura `ForegroundServiceStartNotAllowedException` sin reintentos agresivos.
- `BootReceiver` está **deshabilitado por defecto** (`android:enabled="false"`); el reinicio
  best-effort queda como opt-in futuro, sin UI en esta fase y sin promesas.
- Detalle y justificación del tipo de FGS: `docs/FOREGROUND_SERVICE.md`.

## 6. Recuperación con WorkManager

- `GatewayRecoveryWorker` comprueba: `manualEnabled`, no `adminPaused`, dispositivo enlazado y
  red disponible; solo entonces intenta `GatewayService.start` y siempre devuelve éxito para
  no encadenar reintentos artificiales.
- No se usa WorkManager para mantener el socket: el worker no abre WebSocket.
- `HistoryCleanupWorker` ahora también purga `gateway_connection_events` y
  `gateway_commands` con más de 30 días; los heartbeats no se almacenan.
- Sin WakeLocks permanentes ni alarmas exactas.

## 7. Persistencia (Room v4)

- `gateway_runtime_state` (fila única): intención manual, pausa administrativa, estado,
  `connectionId`, último error, timestamps y número de intento.
- `gateway_configuration` (fila única): versión, intervalos, SIMs permitidas/por defecto y
  `remoteSmsAvailable=false`; **nunca tokens**.
- `gateway_connection_events` (índice por `at`) para el historial de ciclo de conexión;
  `gateway_commands` para comandos; `gateway_diagnostics` (fila única) con el último snapshot.
- `MIGRATION_3_4` crea las cinco tablas y el índice; `Migration3To4Test` lo verifica sobre un
  esquema v2 → v3 → v4, incluidas filas heredadas.

## 8. UI

- **Estado del gateway** (`GatewayStatusScreen`): interruptor, estado con tono, configuración
  (versión, intervalo, connectionId, últimas marcas), último error, avisos contextuales
  (pausa admin, revocado, permiso, vínculo, parada manual), vista del servidor (presencia,
  motor, SIM, envío remoto no disponible), refrescar/reconectar, subir diagnóstico, últimos
  eventos y comandos.
- **Dashboard**: interruptor del gateway + estado + acceso a la pantalla; **Ajustes**: acceso.
- **Integraciones**: botón "Probar conexión" contra `devices/:id/connection` con resultado o
  aviso de fallo; la guía sigue indicando que el envío remoto no está disponible.
- `GatewayStatusViewModel` combina estado del manager (StateFlow) con eventos/comandos de Room
  y estado de servidor por REST; refresco y subida de diagnóstico con indicador de ocupado.

## 9. Seguridad

- Token de dispositivo por Keystore, solo en cabecera, renovado por single-flight; el refresh
  nunca sale por WebSocket.
- El token de diagnóstico de desarrollo sigue separado (`WS_DIAGNOSTIC_TOKEN`, vacío en
  release) y su socket solo se abre en primer plano.
- No se registran tokens, números ni contenido; los diagnósticos se sanean antes de enviarse.
- No se implementan mecanismos de evasión (sin START_STICKY como garantía, sin alarmas
  exactas, sin pedir exclusión de batería automáticamente).
- TLS intacto; cleartext solo en redes de desarrollo declaradas.

## 10. Evidencia de verificación

| Comprobación | Resultado |
| --- | --- |
| `./gradlew testDebugUnitTest` | ✅ 124/124 pruebas en 26 clases |
| `./gradlew assembleDebug` | ✅ APK generado (`app/build/outputs/apk/debug/app-debug.apk`) |
| `./gradlew lintDebug` | ✅ 0 errores (80 warnings heredados: recursos sin usar, versiones de dependencias, plurales) |
| Pruebas nuevas | `GatewayBackoffTest`, `GatewayProtocolTest`, `DeviceGatewaySocketUrlTest`, `Migration3To4Test` |
| Ejecución en emulador/dispositivo | ⏳ no realizada en esta fase |
| Pruebas físicas de segundo plano | ⏳ no realizadas; ver `docs/PHYSICAL_DEVICE_TEST_PLAN.md` |

## 11. Limitaciones conocidas

- **Sin envío remoto**: no se ejecutan `sms.job.*`; `remoteSmsAvailable=false` en toda la UI.
- **Sin pruebas físicas ni de emulador**: compilación y pruebas JVM no demuestran el
  comportamiento real de Doze/OEM.
- **`dataSync` provisional**: Android 15 limita este tipo a ~6 h/24 h; revisar antes de
  producción (ver `docs/FOREGROUND_SERVICE.md` y `docs/BATTERY_RESTRICTIONS.md`).
- **BootReceiver deshabilitado** y sin UI de opt-in; el reinicio no se promete.
- **WorkManager** no garantiza reanudación inmediata; es red de seguridad best-effort.
- **Diagnóstico** sube un snapshot saneado; no sustituye logs del servidor.

## 12. Ficheros principales

- `core/gateway/`: `GatewayManager.kt`, `DeviceGatewaySocket.kt`, `GatewayProtocol.kt`,
  `GatewayBackoff.kt`, `GatewayService.kt`, `BootReceiver.kt`.
- `core/database/`: `GatewayEntities.kt`, `GatewayDaos.kt`, `JaquiSmsDatabase.kt` (v4 +
  `MIGRATION_3_4`).
- `data/repository/GatewayRepository.kt`; `core/network/devices/*` (REST de dispositivo).
- `workers/GatewayRecoveryWorker.kt`, `workers/HistoryCleanupWorker.kt`.
- `features/gateway/` (pantalla, ViewModel, etiquetas), `features/dashboard`,
  `features/settings`, `features/integrations`.
- Tests: `core/gateway/*Test.kt`, `core/database/Migration3To4Test.kt`.
- Documentación: `docs/GATEWAY_RUNTIME.md`, `FOREGROUND_SERVICE.md`,
  `RECONNECTION_STRATEGY.md`, `WORKMANAGER_RECOVERY.md`, `BATTERY_RESTRICTIONS.md`,
  `GATEWAY_STATE_MACHINE.md`, `ANDROID_COMPATIBILITY_MATRIX.md`, `PHYSICAL_DEVICE_TEST_PLAN.md`.
