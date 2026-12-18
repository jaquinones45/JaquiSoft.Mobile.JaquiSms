# Seguridad — JaquiSoft.Mobile.JaquiSMS

## Permisos

| Permiso | Motivo |
| --- | --- |
| `SEND_SMS` | Enviar únicamente SMS de prueba solicitados por el usuario |
| `READ_PHONE_STATE` | Listar SIM/suscripciones y estado de telefonía |
| `INTERNET` | REST y WebSocket con el backend |
| `ACCESS_NETWORK_STATE` | Diagnóstico de conectividad y reconexión |
| `POST_NOTIFICATIONS` | Notificación continua del gateway cuando está activado |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` | Servicio en primer plano tipado `dataSync` para el gateway opt-in |
| `RECEIVE_BOOT_COMPLETED` | Preparado para el reinicio best-effort; el `BootReceiver` está deshabilitado por defecto |

No se solicitan `READ_SMS`, `RECEIVE_SMS` ni servicios de accesibilidad. La app nunca lee la bandeja personal.

## Datos

- Solo se guardan en Room mensajes manuales/de prueba y el estado de los trabajos remotos;
  el contenido remoto (destinatario y cuerpo) se purga del dispositivo tras el envío y solo se
  conserva la forma enmascarada.
- El historial se aisla por scope (`LOCAL`, `USR:<id>`, `ACC:<id>`); iniciar sesión nunca
  reasigna filas previas y cambiar de cuenta no expone datos de otra.
- El destinatario se muestra enmascarado en el historial.
- No se recopila IMEI, serial ni identificadores restringidos.
- `android:allowBackup="false"` para evitar copias del historial o del snapshot cifrado.
- El historial se elimina automáticamente tras 14 días (WorkManager) y puede borrarse
  manualmente; los eventos y comandos del gateway se podan a 30 días.
- El servidor registra auditoría de acciones de cuenta (sin contraseñas ni tokens).

## Credenciales y sesión

- `core/security/SecureSecretStore` envuelve Android Keystore (AES-256/GCM, alias
  `jaquisms_secret_store`) y `core/auth/SecureTokenStorage` guarda allí el **refresh token**,
  el snapshot de sesión y la cuenta activa. El **access token solo vive en memoria**.
- Las credenciales **nunca** se guardan en texto plano en Room, preferencias ni logs; el
  refresh token se borra al cerrar sesión o ante rechazo definitivo del servidor.
- `core/deviceauth/SecureDeviceTokenStorage` guarda las credenciales del dispositivo
  cifradas por cuenta (`device:<accountId>:*`); `DeviceSessionManager.clearAll()` se ejecuta
  en logout/expiración y al revocar el dispositivo se limpia el vínculo local.
- Cambiar de cuenta no transfiere dispositivos ni reutiliza tokens de otra cuenta.
- Refresh opaco rotativo con ventana de gracia en backend; reutilización fuera de ventana ⇒
  revocación de la familia y `SessionExpired` local.
- `TokenAuthenticator`/`DeviceTokenAuthenticator`: refresh single-flight con `Mutex`, un solo
  reintento por llamada, nunca sobre `auth/refresh` y **sin cerrar sesión** por errores
  transitorios.
- `SessionManager` decide la navegación: tras logout no quedan pantallas privadas en el back
  stack (verificado en emulador para fase 03). `installationId` no es secreto y se conserva al
  cerrar sesión.
- **API Keys**: el secreto completo se mantiene solo en `ApiKeySecretStore` (memoria) y se
  borra al salir de la pantalla de creación; `FLAG_SECURE` mientras está visible; el
  portapapeles se marca como sensible en Android 13+; no se copia automáticamente ni se
  guarda en Room/preferencias/archivos. No existe pantalla de recuperación.
- El token de diagnóstico es de desarrollo (`BuildConfig.WS_DIAGNOSTIC_TOKEN`), vacío en release; no es un secreto de producción.

## Autenticación social (fase 09.1)

- Google usa **Credential Manager** con ID token (sin WebView ni WebView embebida) y GitHub usa
  **Chrome Custom Tabs**; los `client_secret` y cualquier secreto OAuth viven **solo en el
  backend**, nunca en el APK ni en `BuildConfig`.
- El callback de GitHub llega por **App Link** `https://api.jaquisms.jaquisoft.com/auth/mobile/callback`;
  antes de procesar nada se valida `scheme == https`, host y ruta contra
  `BuildConfig.OAUTH_ANDROID_RETURN_URL` con `OkHttp`. Enlaces con host/ruta ajenos, sin `tx` o
  con transacción desconocida se ignoran o rechazan sin tocar la sesión.
- Solo se almacenan los tokens propios de JaquiSMS (`SecureSecretStore`); no se persisten
  access tokens de Google/GitHub ni se vinculan cuentas automáticamente por correo.
- Vincular/desvincular exige sesión activa y reautenticación; está protegido el último método de
  acceso. Detalle en `docs/auth/*.md` y `docs/PHASE_09_1_REPORT.md`.

## Transporte

- Release: HTTPS/WSS obligatorio (`API_BASE_URL=https://api.jaquisms.jaquisoft.com/`).
- `usesCleartextTraffic="false"`; `network_security_config.xml` permite HTTP solo para localhost, emulador (10.0.2.2/10.0.3.2) y rangos LAN privados de desarrollo.
- **No** se desactiva la validación TLS ni se aceptan certificados arbitrarios.
- El socket usa `wss://` derivado de la URL HTTPS.

## Envío remoto de SMS (fase 06)

- La ejecución remota exige **autorización local explícita** (switch), gateway activado por el
  usuario, estado READY, permisos, ventana horaria y SIM disponible. Una API Key o el servidor
  nunca habilitan el gateway ni la ejecución.
- El token de ejecución del `accept` vive solo en memoria (`ConcurrentHashMap`) y nunca se
  persiste en Room, preferencias ni logs.
- Los segmentos se persisten antes de llamar a `SmsManager`; una interrupción o ambigüedad
  termina en `UNKNOWN` sin reenvío automático y sin botón de reenvío.
- Los hints WS solo despiertan la sincronización; no contienen destinatario, cuerpo ni
  autorización. `sms.job.cancelled` solo afecta trabajos aún no iniciados.
- El certificado y TLS se validan siempre; el socket y el REST usan el cliente de dispositivo
  (Device Token), nunca el token de usuario.
- Notificaciones de resultado sin números completos ni contenido del mensaje.
- La prueba de envío desde la UI advierte explícitamente que se enviará un SMS real y requiere
  confirmación; no se ejecuta desde pruebas automatizadas.

## Envío de SMS

- Solo por acción explícita del usuario, con diálogo de confirmación y aviso de costos.
- Multipart con callbacks SENT/DELIVERED; los `PendingIntent` usan `FLAG_IMMUTABLE` y request codes únicos.
- Si el resultado de envío/entrega es incierto se marca `UNKNOWN`; **no** se reintenta automáticamente para evitar duplicados.
- Protección contra doble pulsación (`sending` en el ViewModel).

## WebSocket

- **Diagnóstico**: solo en primer plano; cierra con backoff y heartbeat al pasar a segundo
  plano. Token de desarrollo por query/encabezado solo en debug; no se registra.
- **Gateway de dispositivo** (fase 05): `wss://` derivado de la URL HTTPS, autenticación solo
  con Device Access Token en `Authorization: Bearer` (nunca en query ni en la URL); el Device
  Refresh Token no se transporta por el socket. Identificadores del servidor no se tratan como
  credenciales. No ejecuta SMS: solo estado, configuración y comandos de allow-list.

## Foreground Service y segundo plano

- El servicio solo existe si el usuario lo activa explícitamente (interruptor con explicación);
  notificación continua que muestra únicamente el estado, sin tokens, números ni contenido.
- `START_NOT_STICKY`, sin WakeLocks permanentes, sin alarmas exactas y sin pedir exclusión de
  batería automáticamente. `BootReceiver` deshabilitado por defecto.
- `dataSync` está sujeto a la cuota de Android 15 (~6 h/24 h); es una decisión provisional a
  revisar antes de producción (ver `docs/FOREGROUND_SERVICE.md`).
- WorkManager solo reintenta arrancar el servicio en ventanas permitidas; nunca mantiene el
  socket ni encadena trabajos para evadir límites.

## Riesgos conocidos y mitigaciones futuras

| Riesgo | Mitigación |
| --- | --- |
| Base Room sin cifrar | Contiene SMS manuales/de prueba, estados de trabajos remotos y ajustes; destinatario/cuerpo remoto se purga tras enviar y las credenciales (usuario y dispositivo) y las API Keys nunca se escriben ahí |
| HTTP en red local de desarrollo | Restringido por `network_security_config`; release bloquea cleartext |
| Errores de operador en envío | Estado `UNKNOWN` y verificación manual; no reintentos ciegos |
| Fabricantes agresivos con segundo plano | Gateway opt-in, notificación visible y guía por fabricante; comportamiento real pendiente de pruebas físicas |
| Cuota `dataSync` de Android 15 | Tipo de FGS documentado como provisional; revisar antes de producción |
| Estado del gateway en Room | Solo intención/estado y configuración saneada; nunca tokens ni contenido de mensajes |
| Sesión robada en dispositivo | Refresh rotativo con detección de reutilización, revocación por sesión, `logout-all` y revocación de dispositivos; MFA previsto |
| Clave de API filtrada | Hash en backend, revelación única, rotación y revocación; portapapeles sensible y sin copia automática |
| Token en memoria tras compromiso del proceso | JWT corto (15 min) y TLS obligatorio; sin persistencia del access token |
| Envío remoto no autorizado | Autorización local + guarda de nueve pasos + hints WS no autorizantes; sin reenvío automático |
| Duplicado por reintento de sincronización | `eventId` y `segmentKey` idempotentes en cliente y servidor; índice único de callbacks |
## Fase 07 — administración móvil

- Las páginas de administración usan usuario + cuenta activa (`X-Account-Id`); los API Keys
  solo se usan en integraciones externas.
- `sms:cancel` es un scope separado de `sms:send`; cancelar nunca autoriza envío.
- Las claves se muestran una sola vez y no se persisten en Room, DataStore, logs ni
  navegación; rotación/revocación requieren confirmación.
- El diagnóstico excluye API Keys, tokens, contraseñas y destinatarios completos.
- Las feature flags solo ocultan UI; toda acción se autoriza en el backend.
- La UI de webhooks existe desde la fase 08 y solo se muestra con `WEBHOOKS_UI_ENABLED`
  activa en backend.

## Fase 08 — webhooks y recursos para desarrolladores

- El secreto de firma de webhook se entrega **solo en memoria** (`WebhookSecretStore`);
  nunca se escribe en Room, DataStore, logs, navegación ni `SavedStateHandle`.
- La copia del secreto usa `SecureClipboard` (marca de contenido sensible cuando la API lo
  permite); la pantalla se limpia al salir y tras rotar el secreto.
- La app nunca entrega, firma ni valida webhooks: solo muestra el contrato y los ejemplos.
- El reintento manual de entregas solo está disponible en estados reintentables y puede
  fallar con `503 WEBHOOK_DISABLED` si el backend deshabilita el replay.
- La documentación de API y ejemplos no contiene claves ni tokens reales; el enlace a
  Swagger se abre en el navegador del sistema.

## Fase 09 — endurecimiento de release

- `FLAG_SECURE` en login, registro, recuperación, clave API creada, detalle de
  clave y secreto de webhook (6 puntos de uso de `SecureWindowEffect`).
- `SecureClipboard` con limpieza automática; el diagnóstico copiado es saneado
  (sin teléfonos, tokens ni contenido de SMS).
- `android:usesCleartextTraffic="false"`, network security config restrictiva,
  `allowBackup="false"` y reglas de extracción de datos.
- `BootReceiver` deshabilitado por diseño; el gateway no se reinicia solo tras
  un reboot.
- Release con R8 y `shrinkResources`; sin logs de tokens.
- Riesgos residuales: firma pendiente (keystore del propietario), pruebas en
  dispositivos reales y estabilidad prolongada ⏳; auditoría dinámica no
  realizada.
- **JaquiSMS Connect (fase 10.7)**: el token del App Link `jqc_...` se valida por forma y
  host, no se registra ni se persiste; `CAMERA` se solicita solo en tiempo de ejecución para
  el escáner y no se añaden permisos de lectura/escritura de SMS personales ni IMEI; no se
  muestran ni almacenan API Keys completas ni secretos de webhook; solo se mantienen las 3
  pestañas existentes y los mecanismos de autenticación de dispositivo/sesión actuales.
