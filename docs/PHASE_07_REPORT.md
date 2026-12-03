# Phase 07 Report — Android (JaquiSoft.Mobile.JaquiSMS)

Fecha: 2026-11-28 · Prompt 07 (interfaz móvil comercial, dashboard e integraciones).

## Alcance entregado

- Design system Material 3 centralizado con tokens §6 y modo claro/oscuro + es/en.
- Navegación tipada con rutas nuevas: `usage`, `pending_messages`, `consent`.
- Splash y onboarding de 7 pasos con solicitud real de permisos.
- Dashboard con datos reales: summary, usage, devices, activity, features; banner offline
  y reintento.
- Nueva pantalla de consumo con gráfico Canvas nativo y costo estimado COP (tarifa de
  referencia declarada).
- Historial con pestañas Servidor/Local, paginación por cursor y filtros persistidos.
- Detalle de mensaje con timeline real del servidor y cancelación auditada.
- Pendientes con cancelación confirmada (sin reenvío automático).
- Consentimiento y supresiones contra `/sms/recipients/*` con validación E.164.
- API Keys: nuevo scope `sms:cancel` (backend y app), wizard de mínimo privilegio
  existente reutilizado, rotación/revocación con confirmación.
- Guía de integración ampliada: cURL, JS/TS, TS tipado, Node, NestJS, Python, PHP, C# +
  envío/cancelación.
- Ajustes: accesos a consumo/pendientes/consentimiento, tarjeta de feature flags (solo
  visualización), nota de diagnóstico saneado.

## Verificación real

| Comando | Resultado |
|---|---|
| `./gradlew compileDebugKotlin` | ✅ BUILD SUCCESSFUL |
| `./gradlew testDebugUnitTest` | ✅ 142 pruebas, 0 fallos (incluye `Phase07ContractsTest`) |
| `./gradlew assembleDebug` | ✅ APK generado |
| `./gradlew lintDebug` | ✅ 0 errores, 111 warnings |
| Pruebas instrumentadas Compose | ⏳ no ejecutadas (sin emulador) |
| Capturas de pantalla | ⏳ no disponibles (sin emulador/dispositivo) |

APK: `app/build/outputs/apk/debug/app-debug.apk` (~22.5 MB).

## No completado en esta fase

- BiometricPrompt real: opcional; la flag existe y la app la muestra, pero el bloqueo
  biométrico no se activó (se documenta como pendiente, no como hecho).
- Webhooks UI: permanece deshabilitada (`WEBHOOKS_UI_ENABLED=false`) hasta fase 08.
- Envío remoto real y pruebas físicas: requieren autorización explícita.

## Riesgos y notas

- El costo COP es una estimación local; no proviene del operador.
- La app depende de que el backend exponga `/dashboard/*` y `/usage/*` de fase 07.
- Los filtros del historial se guardan en `SavedStateHandle`; no contienen secretos.