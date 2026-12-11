# Auditoría visual — Fase 10.5

Auditoría real en emulador de las tres pestañas (Inicio, Conexión, Ajustes) en
claro/oscuro y ES/EN. Documento generado a partir de capturas tomadas el
2026-12-10; no contiene resultados simulados.

## Entorno de la auditoría

| Elemento | Valor |
| --- | --- |
| Emulador | `Pixel_7` (AVD), Android `android-37.0` (API 37), Google APIs Play Store |
| Pantalla | 1080 × 2400 px, densidad 420 dpi (~6.4") |
| Build instalado | `app-dev-debug.apk` (`com.jaquisoft.jaquisms.dev`) |
| API | Backend local `JaquiSoft.Api.JaquiSMS` en `http://10.0.2.2:3100/` |
| Base de datos | MongoDB 8.2 local (servicio de Windows) |
| Redis | No instalado (`REDIS_URL` vacío → colas inline) |
| Cuenta | Cuenta de prueba local creada por el endpoint real `POST /auth/register` y verificada leyendo el outbox de desarrollo (`dev-mail/`), nunca desde logs |
| Permisos | Concedidos en la instalación (`adb install -g`), equivalentes a aceptarlos en el asistente |
| Tema / idioma | Tema del sistema (`cmd uimode night`) y locale del dispositivo (`cmd locale set-device-locale`) |

Idioma: el cambio de idioma se hizo a nivel de dispositivo porque el emulador
usa imagen Play Store (sin `adb root`); la app sigue el locale del sistema, que
es su comportamiento normal.

## Capturas

Todas las imágenes están en `docs/ui-audit/phase-10-5/`.

| Pantalla | Claro EN | Oscuro EN | Claro ES | Oscuro ES |
| --- | --- | --- | --- | --- |
| Inicio | [en-light-home.png](ui-audit/phase-10-5/en-light-home.png) | [en-dark-home.png](ui-audit/phase-10-5/en-dark-home.png) | [es-light-home.png](ui-audit/phase-10-5/es-light-home.png) | [es-dark-home.png](ui-audit/phase-10-5/es-dark-home.png) |
| Conexión | [en-light-connection.png](ui-audit/phase-10-5/en-light-connection.png) | [en-dark-connection.png](ui-audit/phase-10-5/en-dark-connection.png) | [es-light-connection.png](ui-audit/phase-10-5/es-light-connection.png) | [es-dark-connection.png](ui-audit/phase-10-5/es-dark-connection.png) |
| Ajustes | [en-light-settings.png](ui-audit/phase-10-5/en-light-settings.png) | [en-dark-settings.png](ui-audit/phase-10-5/en-dark-settings.png) | [es-light-settings.png](ui-audit/phase-10-5/es-light-settings.png) | [es-dark-settings.png](ui-audit/phase-10-5/es-dark-settings.png) |

La pantalla de inicio de sesión no se capturó: usa `FLAG_SECURE` por seguridad
(las capturas salen negras a propósito). El asistente de configuración se
completó por la UI real antes de entrar a las pestañas.

## Hallazgos

### P1 — Las rutas `dashboard/*` y `usage/*` no enviaban `X-Account-Id` (403) — ✅ corregido

- Evidencia visual: banner de error en Inicio con el mensaje del servidor
  "Selecciona una cuenta para esta operación." (visible tal cual, incluso en EN).
- Evidencia de backend: 12 de 12 llamadas `GET /api/v1/dashboard/summary`
  respondieron **403** durante la auditoría.
- Causa raíz: `AuthInterceptor.isAccountScopedPath()` solo marcaba `accounts`,
  `devices`, `api-keys` y `webhooks`; `dashboard/*` y `usage/*` quedaban fuera y
  viajaban sin cabecera, aunque el `AccountContextGuard` del backend la exige.
  Ver `core/network/auth/AuthInterceptor.kt:39`.
- Efecto: Inicio no mostraba datos reales (contadores y actividad en cero/error) y
  exponía el texto crudo del backend. Conexión no se veía afectada porque sus
  rutas sí estaban cubiertas.
- Corrección (2026-12-11): se añadieron `dashboard` y `usage` (con sus prefijos)
  a las rutas con contexto de cuenta y pruebas de regresión en
  `AuthInterceptorTest`. Verificado en emulador con el APK reconstruido:
  `dashboard/summary` responde **200**, desaparece el banner y aparece
  "Actividad reciente"; el nombre del dispositivo pasa a venir del servidor.
  Captura: [after-p1-fix-home.png](ui-audit/phase-10-5/after-p1-fix-home.png).

### P2 — Mensajes de error del servidor sin traducir

- Evidencia: en EN se muestra "Selecciona una cuenta para esta operación."
  (`en-light-home.png`).
- Recomendación: mapear `AppErrorCode` a strings localizados y no mostrar
  `error.message` crudo en la UI. Aplica a cualquier error de API, no solo a este.

### P2 — Copia incompleta en Ajustes ES

- "Sesión de" es una traducción literal de "Signed in as" y queda incompleta.
  Recomendación: "Sesión iniciada como" (o simplemente "Usuario").

### P2 — Etiqueta y valor casi sin separación en Ajustes ES

- Fila "Permiso de estado del teléfono / SIM" → "Concedido": el texto largo deja
  ~4 px entre etiqueta y valor; en pantallas algo más estrechas o con fuente
  ampliada puede solaparse. Recomendación: `weight` en la etiqueta con wrap o
  `maxLines` + elipsis, y separación mínima garantizada.

### P3 — Botón "Estado del gateway" parte en dos líneas

- En Ajustes ES el botón "Estado del gateway" ocupa dos líneas y queda más alto
  que su vecino "Dispositivos". Se ve desalineado. Recomendación: acortar la
  etiqueta ("Estado") o permitir `maxLines = 1` en los botones emparejados.

### P3 — "Servidor: No disponible" con gateway pausado

- Inicio muestra "Servidor / No disponible" (punto rojo) mientras el gateway
  está pausado. La API estaba levantada (`GET /api/v1/health` → 200 vía curl),
  pero en la ventana de captura el backend no registró solicitudes de health
  desde la app. Puede ser una mezcla de "sin conexión de gateway" con
  "servidor inalcanzable"; conviene verificar el health-check de la app y, si es
  intencional, renombrar la fila ("Conexión del gateway").

## Lo que se ve bien

- Las tres pestañas mantienen jerarquía y espaciado consistentes en claro y
  oscuro; contraste de texto y botones correcto en ambos temas.
- Los estados no dependen solo del color: cada punto va acompañado de texto.
- Los textos largos en ES (descripción del gateway, banner de error) hacen wrap
  sin desbordarse ni cortar palabras.
- Conexión no trunca el Device ID completo ni la URL de API en 1080 px.
- Ajustes EN en ambos temas no presenta solapamientos.
- El banner de error crece en altura con el texto en ES sin pisar el contenido.

## Verificación de la corrección P1

| Comprobación | Resultado |
| --- | --- |
| `AuthInterceptorTest` (incluye `dashboard` y `usage`) | ✅ |
| `:app:assembleDevDebug` | ✅ BUILD SUCCESSFUL |
| `:app:testDevDebugUnitTest` | ✅ 214 pruebas, 0 fallos |
| `:app:lintDevDebug` | ✅ 0 errores, 201 advertencias |
| `GET /api/v1/dashboard/summary` en emulador | ✅ 200 (antes 403 ×12) |
| Captura tras la corrección | ✅ banner ausente y "Actividad reciente" visible |

## No cubierto

- Pantallas pequeñas/medianas/grandes adicionales, tablet y plegables.
- Escala de fuente del sistema distinta de la predeterminada (p. ej. 130 %).
- Rotación horizontal.
- Textos RTL.

Estos puntos quedan pendientes para una segunda pasada; no se afirman resultados
que no se hayan capturado.

## Reproducción

```powershell
# Backend local (MongoDB en marcha; secretos efímeros solo en el proceso)
cd JaquiSoft.Api.JaquiSMS
pnpm build
node dist/main.js

# Emulador y app
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Pixel_7 -no-window -no-audio -gpu swiftshader_indirect
& $adb install -r -g JaquiSoft.Mobile.JaquiSMS\app\build\outputs\apk\dev\debug\app-dev-debug.apk
& $adb shell am start -n com.jaquisoft.jaquisms.dev/com.jaquisoft.jaquisms.MainActivity

# Tema / idioma
& $adb shell cmd uimode night yes            # o "no"
& $adb shell cmd locale set-device-locale es-ES   # o en-US
```

Nota: con `REDIS_URL` vacío el health del backend responde `degraded`; es
esperado en local y no se usó como excusa para omitir capturas.
