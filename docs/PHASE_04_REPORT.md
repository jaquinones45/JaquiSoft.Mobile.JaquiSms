# Informe — Fase 04 · Dispositivos, Device ID, API Keys e Integraciones (Android)

Fecha: 28 nov 2026 · Proyecto: `JaquiSoft.Mobile.JaquiSMS`.

> Informe backend: [`../../JaquiSoft.Api.JaquiSMS/docs/PHASE_04_REPORT.md`](../../JaquiSoft.Api.JaquiSMS/docs/PHASE_04_REPORT.md).

## 1. Alcance entregado

- Autenticación de dispositivo desde la app: registro con `installationId`, recepción de
  Device Access/Refresh Token cifrados con Android Keystore, refresh single-flight y logout.
- Pantallas de **Mis dispositivos**, **Registrar dispositivo**, **Detalle**, **Ajustes del
  dispositivo** y **Banner de vínculo** en el dashboard.
- **Integraciones**: dispositivo seleccionado, datos copiables (URL, Device ID, SIM), lista de
  API Keys y guía de integración.
- **Wizard de API Key** en 5 pasos, pantalla de clave generada de una sola vez y detalle con
  edición, pausa/reanudación, rotación y revocación.
- **Dashboard** ampliado con estado real de dispositivo, motor SMS local y gateway remoto.
- Localización es/en, tema M3 claro/oscuro y accesibilidad en todas las pantallas nuevas.

Sin cambios de alcance: no hay envío remoto, ni foreground service persistente, ni
`READ_SMS`/`RECEIVE_SMS`, ni copia automática de secretos.

## 2. Identidades en la app

| Elemento | Origen | Almacenamiento |
| --- | --- | --- |
| Session de usuario | Login | `SecureTokenStorage` (Keystore AES/GCM) |
| Device tokens | `POST devices/register` / `device-auth/refresh` | `SecureDeviceTokenStorage` (Keystore), por `device:<accountId>` |
| Device ID | Backend | Room/estado de vínculo; es público, copiable |
| Installation ID | App (generado, no hardware) | Preferencias locales |
| API Key completa | Respuesta de creación/rotación | `ApiKeySecretStore` **en memoria**, se borra al salir |

- Las pantallas de administración usan **User Token** con `X-Account-Id`.
- La API Key nunca se usa para administrar la cuenta ni otras claves.
- Logout y expiración de sesión ejecutan `clearAll()` de credenciales de dispositivo.
- Cambiar de cuenta **no** transfiere el dispositivo: se enlaza solo el de la nueva cuenta y,
  si no existe, queda sin dispositivo. Ver `DEVICE_ACCOUNT_ISOLATION.md`.

## 3. Pantallas

- **Registrar dispositivo**: nombre, fabricante, modelo, versión de Android, capacidades SMS
  detectadas, SIMs y propietario (cuenta activa). Acción "Registrar este celular" y éxito con
  "Tu dispositivo está registrado", copiar Device ID, crear primera API Key y volver al
  dashboard. No afirma que el gateway remoto esté activo.
- **Mis dispositivos**: lista con Device ID abreviado, estado, SIM, última actividad,
  indicador del dispositivo actual, búsqueda y filtros; acciones pausar/reanudar/revocar/editar.
  Estados vacío, carga y error; sin datos ficticios.
- **Detalle**: información general, estado (incluye motor SMS local), permisos, última
  actividad, SIMs, límites, claves autorizadas, copiar Device ID, editar, pausar, revocar y
  ajustes. Nunca muestra Device Tokens.
- **Ajustes del dispositivo**: Gateway habilitado (informativo, deshabilitado en backend),
  SIM por defecto, SIMs permitidas, límites, segmentos, internacional y zona horaria.
- **Integraciones**: barra inferior Inicio | Historial | Integraciones | Ajustes; dispositivo
  seleccionado; URL, Device ID y SIM copiables; API Keys con nombre, prefijo enmascarado,
  `LIVE`/`TEST`, estado, dispositivos, creación y último uso; crear/detalle/guía.
- **Wizard y clave generada**: ver `API_KEY_CREATION_FLOW.md`. Advertencia textual exacta,
  `FLAG_SECURE`, portapapeles sensible y JSON de configuración sin persistencia.
- **Guía de integración**: 3 pasos con `curl`, JS/TS y Python contra
  `POST /api/v1/integrations/validate`; SMS remoto documentado como no disponible.
- **Dashboard**: cuenta activa, dispositivo actual, Device ID, registro, motor SMS local,
  conexión remota, SIM, número de dispositivos y claves activas, y acciones rápidas. Separa
  claramente "Dispositivo registrado", "Motor SMS local" y "Gateway remoto: pendiente".

## 4. Red y errores

- Interceptores separados de usuario y de dispositivo; el refresh de dispositivo no reutiliza
  el del usuario.
- Errores traducidos (`AppErrorCode.messageRes()`), incluidos `REMOTE_SMS_NOT_AVAILABLE`,
  `API_KEY_REVOKED`/`PAUSED`, `DEVICE_*` y permisos insuficientes.
- No se cierra sesión por errores transitorios.

## 5. Verificación ejecutada en este equipo

| Comprobación | Comando | Resultado |
| --- | --- | --- |
| Compilación | `./gradlew :app:compileDebugKotlin` | BUILD SUCCESSFUL |
| Unitarias | `./gradlew :app:testDebugUnitTest -ProbolectricDeps=…` | **20 suites / 104 pruebas**, 0 fallos |
| Lint | `./gradlew :app:lintDebug` | BUILD SUCCESSFUL |
| Strings es/en | comprobación de claves | 750 claves únicas por idioma, 0 referencias sin resolver |

Suites nuevas o ampliadas en esta fase: `DeviceSessionManagerTest`, `DeviceAuthInterceptorTest`,
`DeviceMappersTest`, `ApiKeyRepositoryTest`, `ApiKeySecretStoreTest`,
`ApiKeyWizardValidationTest`, más la actualización de `AuthRepositoryTest` al nuevo
`AuthApiProvider` con cliente de dispositivo.

**No verificado**: ejecución en dispositivo/emulador de las pantallas nuevas (solo
compilación, Robolectric y lint); pruebas de instrumentación Compose; interacción real con
un backend en la LAN.

## 6. Limitaciones conocidas

- El "gateway remoto" se muestra como pendiente; el foreground service persistente es fase 06.
- Sin envío remoto de SMS: el botón de SMS sigue siendo local/manual (fase 02).
- Copia de secretos es manual; no hay exportación automática ni correo.

## 7. Estado de fase

Fase 04 de Android **implementada y compilada**; verificación funcional en dispositivo
pendiente y declarada. La fase 05 **no** se inició.
