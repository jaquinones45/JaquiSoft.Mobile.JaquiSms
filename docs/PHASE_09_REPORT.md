# Informe de Fase 09 — Android

Fecha: 29 de noviembre de 2026
Repositorio: `JaquiSoft.Mobile.JaquiSMS` (el backend tiene su propio informe en
`JaquiSoft.Api.JaquiSMS/docs/PHASE_09_REPORT.md`).

## 1. Resumen

La app quedó lista para release interno/staging: flavors, versionado, R8,
endurecimiento de pantallas sensibles, diagnóstico saneado y documentación de
release. El APK sale **unsigned** hasta que exista keystore autorizado. Sin
dispositivo físico en este entorno, la verificación de segundo plano y
estabilidad queda ⏳.

## 2. Estado inicial

Fase 08: webhooks y documentación para desarrolladores completos; sin flavors
de release, sin `FLAG_SECURE` en login/registro, sin checklist de release ni
guía de firma.

## 3. Hallazgos y remediación

Ver `docs/audit/ISSUES_REGISTER.md`:

- AC-01..AC-03 (críticos): ✅.
- AH-01..AH-06 (altos): ✅.
- AM-01..AM-06 (medios): ✅.
- AL-01..AL-04 (bajos): ✅/ℹ️.
- AI-01..AI-03 (informativos): ℹ️.

## 4. Cambios principales

- Flavors `dev` (`com.jaquisoft.jaquisms.dev`), `staging` (`.staging`) y `prod`
  (`com.jaquisoft.jaquisms`); `versionName 1.0.0`, `versionCode 1`.
- `assembleProdRelease` con R8 y `shrinkResources`; reglas ProGuard.
- `SecureWindowEffect` (`FLAG_SECURE`) en login, registro, recuperación, clave
  API creada, detalle de clave y secreto de webhook (6 usos).
- Diagnóstico: acción **Copiar diagnóstico** con texto saneado (sin teléfonos,
  tokens ni contenido) y `SecureClipboard`.
- `keystore.properties.example`; `keystore.properties` fuera del repo.
- CI: `android-ci.yml`, `android-security.yml`, `android-release.yml`
  (wrapper ejecutable, firma opcional por secretos, sin publicar en Play).
- Documentación: `docs/production/*` (9), `docs/USER_GUIDE_ES.md`,
  `SCREEN_INVENTORY` actualizado a 36 pantallas.
- Corrección de test: `GatewayWebSocketClientTest` espera la suscripción antes
  de conectar (condición de carrera detectada bajo carga).

## 5. Pruebas ejecutadas (reales)

| Tarea | Resultado |
|---|---|
| `testDevDebugUnitTest` | ✅ 156/156 |
| `testProdReleaseUnitTest` | ✅ 156/156 |
| `assembleDevDebug` | ✅ |
| `assembleProdRelease` (R8) | ✅ |
| `lintProdRelease` | ✅ 0 errores, 110 warnings |
| Estabilidad 24/48/72 h | ⏳ plan en `ANDROID_STABILITY_TESTS.md` |
| Pruebas en dispositivo | ⏳ sin hardware |

## 6. Artefactos

- `app/build/outputs/apk/dev/debug/app-dev-debug.apk`
- `app/build/outputs/apk/prod/release/app-prod-release-unsigned.apk`

## 7. Riesgos residuales

- Firma pendiente (decisión del propietario).
- Sin pruebas físicas ni de estabilidad prolongada.
- Comportamiento de segundo plano depende del fabricante.
- Sin auditoría dinámica de la app.

## 8. Clasificación

**READY_FOR_STAGING** (build interno), condicionado a firma y pruebas físicas
para piloto.

## 9. Restricciones respetadas

Sin Firebase, sin proveedores externos de SMS, sin lectura de SMS personales,
sin evasión de restricciones, sin iOS, sin secretos en logs ni repositorio, sin
envíos reales durante pruebas.