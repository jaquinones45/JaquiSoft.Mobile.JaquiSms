# PHASE 10_5 REPORT — Simplificación total de la experiencia

Fecha: 2026-12-10 · Repo: `JaquiSoft.Mobile.JaquiSMS` · Backend: sin cambios

## 1. Auditoría inicial

- 4 pestañas (Inicio, Historial, Integraciones, Ajustes), ~35 destinos, 29 ViewModels,
  203 archivos Kotlin.
- Dashboard técnico con métricas de uso, servidor, dispositivos, cuenta, motor, SIM,
  API/WS, estadísticas y accesos duplicados.
- Ajustes monolítico (cuenta, motor, SIM, permisos, límites, retención, URL, banderas,
  diagnósticos, actualización, borrar historial).
- Onboarding pre-login de 7 pasos informativos; Splash con tagline y texto de carga.
- Clasificación: esencial (Inicio/Conexión/Ajustes), secundaria (historial, dispositivos,
  integraciones), avanzada (webhooks, límites, URL, banderas, diagnóstico, cuentas),
  redundante (métricas duplicadas, múltiples accesos a lo mismo), obsoleta (onboarding
  informativo pre-login).

## 2. Pantallas antes / después

| Métrica | Antes | Después |
| --- | --- | --- |
| Pestañas principales | 4 | 3 |
| Passos de onboarding | 7 pre-login | 3 post-login |
| Pantallas nuevas | — | Home, Connection, AdvancedSettings, SetupWizard |
| Pantallas eliminadas | — | OnboardingScreen pre-login |
| Rutas secundarias | ~31 | conservadas (~33 con `connection` y `advanced_settings`) |

## 3. Navegación

Ver [NAVIGATION_REDESIGN.md](NAVIGATION_REDESIGN.md). `bottomBarRoutes` ahora contiene
`home`, `connection`, `settings`. Todas las rutas funcionales previas siguen registradas
en `JaquiSmsNavHost`.

## 4. Onboarding

Ver [ONBOARDING_FLOW.md](ONBOARDING_FLOW.md). Splash → sesión → Login/Registro →
SetupWizard (Permisos, Dispositivo, Credencial) → Inicio. Omitible y reanudable;
sin secretos persistidos.

## 5. Pantallas simplificadas

- **Inicio**: estado amigable del gateway, una acción, dispositivo/SIM/permisos, SMS de
  hoy/pendientes, actividad reciente; mapper `HomeGatewayPresentation` con 10 estados.
- **Conexión**: credencial primaria, Device ID, API URL, SIM, reemplazar/crear/gestionar.
- **Ajustes**: cuenta, dispositivo, aplicación, acerca de, avanzadas.
- **Splash**: logo + indicador, sin textos promocionales.

## 6. Funciones movidas (no eliminadas)

Historial completo, dispositivos, integraciones/API Keys, webhooks, consumo, pendientes,
consentimiento, diagnósticos, límites, retención, URL de API, banderas, prueba SMS y SMS
remoto → rutas secundarias y `Ajustes → Opciones avanzadas`
([ADVANCED_SETTINGS.md](ADVANCED_SETTINGS.md)).

## 7. Redundancias eliminadas

- Tarjetas de métricas y estado duplicadas del dashboard.
- Accesos repetidos a dispositivos/integraciones desde Inicio y Ajustes.
- Wizard informativo pre-login.
- Textos técnicos en Splash/Inicio.

## 8. Archivos creados

- `features/home/HomeScreen.kt`, `features/home/HomeGatewayPresentation.kt`
- `features/connection/ConnectionScreen.kt`, `features/connection/ConnectionViewModel.kt`
- `features/settings/AdvancedSettingsScreen.kt`
- `features/onboarding/SetupWizardScreen.kt`, `features/onboarding/SetupWizardViewModel.kt`
- `app/src/test/java/.../features/home/HomeGatewayPresentationTest.kt`
- `docs/SIMPLIFIED_UI.md`, `NAVIGATION_REDESIGN.md`, `ONBOARDING_FLOW.md`,
  `PERMISSIONS_FLOW.md`, `CREDENTIALS_FLOW.md`, `ADVANCED_SETTINGS.md`,
  `USER_MIGRATION.md`, `PHASE_10_5_REPORT.md`

## 9. Archivos modificados

- `navigation/Destinations.kt` (rutas `connection`, `advanced_settings`; 3 tabs)
- `navigation/BottomBar.kt` (Inicio | Conexión | Ajustes)
- `navigation/JaquiSmsNavHost.kt` (nuevos destinos y popUpTo)
- `features/dashboard/DashboardViewModel.kt` (`retryGateway`, `selectSim`,
  `requiredPermissions`, `openAppSettings`)
- `features/settings/SettingsScreen.kt` (reescrita simplificada)
- `features/auth/AuthNavHost.kt` (siempre Login)
- `features/splash/SplashScreen.kt`
- `MainActivity.kt` (SetupWizard si `onboardingCompleted == false`)
- `res/values/strings.xml`, `res/values-es/strings.xml`
- Eliminado: `features/onboarding/OnboardingScreen.kt`

## 10. Backend

Sin cambios. No se modificó JaquiLead, ni su API, ni la landing.

## 11. Migración

Room v5 intacto; `onboardingCompleted` reutilizado; usuarios existentes no ven el
asistente; no se fuerza rotación de API Keys. Ver [USER_MIGRATION.md](USER_MIGRATION.md).

## 12. Capturas reales

✅ 12 capturas en emulador `Pixel_7` (API 37, 1080×2400): Inicio, Conexión y
Ajustes en claro/oscuro y ES/EN, con backend local y cuenta de prueba real.
Están en `docs/ui-audit/phase-10-5/` y el análisis completo en
[VISUAL_AUDIT.md](VISUAL_AUDIT.md). La pantalla de login no se captura por
`FLAG_SECURE` (por diseño).

Hallazgos principales de la auditoría:

- **P1 (corregido 2026-12-11):** `dashboard/*` y `usage/*` no enviaban
  `X-Account-Id` (`AuthInterceptor.kt:39`); el backend respondió 403 y Inicio
  mostraba el error crudo. Se añadieron los prefijos y pruebas de regresión;
  verificado en emulador (`dashboard/summary` → 200, banner eliminado,
  actividad visible).
- **P2:** mensajes de error del servidor sin traducir en EN; copia ES "Sesión de"
  incompleta; etiqueta de permiso ES casi pegada a "Concedido".
- **P3:** botón "Estado del gateway" parte en dos líneas en ES; "Servidor / No
  disponible" con gateway pausado resulta ambiguo.

## 13. Resultados de build y pruebas

| Comando | Resultado |
| --- | --- |
| `:app:compileDevDebugKotlin` | ✅ |
| `:app:assembleDevDebug` | ✅ |
| `:app:testDevDebugUnitTest` | ✅ 214 pruebas, 0 fallos (196 previas + 16 de Home + 2 del interceptor) |
| `:app:lintDevDebug` | ✅ 0 errores, 201 advertencias |

## 14. Bloqueos

Ninguno técnico. La auditoría visual en emulador quedó hecha; sigue pendiente la
validación en dispositivo físico y la verificación read-only de la ruta canónica
actual de JaquiLead para la guía (no se modificó JaquiLead).

## 15. Riesgos

- El flujo "Configurar después" deja Inicio en "Configuración pendiente"; es intencional
  y ofrece acceso directo a Dispositivos.
- La credencial del asistente no restringe SIM (aún no hay SIM ID del backend en ese
  punto); el usuario puede ajustarlo en Integraciones.
- La notificación del FGS en Android 13+ depende del permiso de notificaciones del
  sistema; no se añadió un paso extra al onboarding.
- Usuarios que reinstalen verán el asistente otra vez (por diseño).

## 16. Funciones pendientes

- Traducir los mensajes de error de API en la UI en vez de mostrar el texto crudo.
- Ajustes de copy/layout ES detectados en la auditoría (P2/P3).
- Validación visual en dispositivos físicos, pantallas pequeñas y escala de
  fuente ampliada.
- Guía JaquiLead con la ruta canónica verificada y mención de plan Starter+ cuando el
  producto lo exponga (sin tocar JaquiLead).

## 17. Criterios de aceptación

✅ 3 pestañas · ✅ onboarding de 3 pasos · ✅ permisos contextuales · ✅ registro sin
formularios técnicos · ✅ SIM simple · ✅ credencial mínima · ✅ Home esencial · ✅
historial secundario · ✅ avanzadas agrupadas · ✅ internos operativos · ✅ datos de
usuarios existentes conservados · ✅ seguridad activa · ✅ compila y pruebas pasan.

## 18. Cierre

Fase 10.5 implementada, compilada, probada y documentada. **No se desplegó a producción
y no se modificó JaquiLead.** Ejecución detenida al finalizar esta fase.
