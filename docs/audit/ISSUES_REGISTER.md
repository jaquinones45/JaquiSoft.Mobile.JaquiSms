# Registro de hallazgos Android — Fase 09

## CRITICAL

| ID | Hallazgo | Estado |
| --- | --- | --- |
| AC-01 | `release` sin minificación ni reducción de recursos | ✅ R8 + `shrinkResources`; `assembleProdRelease` OK |
| AC-02 | Sin sabores ni versión/`applicationId` de producción | ✅ `dev`/`staging`/`prod`; `1.0.0`/`1` |
| AC-03 | Sin firma ni proceso de distribución | ✅ firma condicional + `docs/production/ANDROID_SIGNING.md`; ⏳ keystore autorizado |

## HIGH

| ID | Hallazgo | Estado |
| --- | --- | --- |
| AH-01 | Tráfico HTTP en claro permitido | ✅ solo `debug` hacia loopback/emulador |
| AH-02 | Token de diagnóstico en la URL del WebSocket | ✅ cabecera `X-Diagnostic-Token`; prueba unitaria |
| AH-03 | Secretos en portapapeles sin caducidad | ✅ limpieza a los 60 s y al salir de pantalla |
| AH-04 | `FLAG_SECURE` ausente en login/registro/recuperación/detalle de API Key | ✅ `SecureWindowEffect` en 6 pantallas |
| AH-05 | Datos de la app incluidos en backup/transferencia | ✅ `dataExtractionRules` excluye todo |
| AH-06 | FGS sin manejo del límite `dataSync` | ✅ `onTimeout` detiene el servicio |

## MEDIUM

| ID | Hallazgo | Estado |
| --- | --- | --- |
| AM-01 | Sin CI Android | ✅ `android-ci.yml`, `android-security.yml`, `android-release.yml` |
| AM-02 | Sin verificación de release en CI | ✅ `assembleProdRelease` + APK unsigned |
| AM-03 | Diagnóstico sin copia saneada | ✅ botón "Copiar diagnóstico" sin secretos |
| AM-04 | Sin plantilla de keystore | ✅ `keystore.properties.example` |
| AM-05 | ProGuard por defecto | ✅ reglas Retrofit/OkHttp/serialization/Room/Hilt |
| AM-06 | Sin documentación de release | ✅ `docs/production/*` |

## LOW

| ID | Hallazgo | Estado |
| --- | --- | --- |
| AL-01 | Deprecaciones Compose | ⏳ no bloqueantes |
| AL-02 | 110 warnings de Lint, 0 errores | ℹ️ aceptados |
| AL-03 | `BootReceiver` deshabilitado | ✅ por diseño; no reinicia tras reboot |
| AL-04 | Iconos no auto-mirrored | ⏳ cosmético |

## INFORMATIONAL

| ID | Hallazgo | Estado |
| --- | --- | --- |
| AI-01 | Sin dispositivo físico | ⏳ pruebas documentadas |
| AI-02 | Estabilidad 24/48/72 h | ⏳ plan definido |
| AI-03 | Sin keystore de producción | ⏳ requiere autorización del propietario |