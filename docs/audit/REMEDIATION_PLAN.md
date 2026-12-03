# Plan de remediación Android — Fase 09

1. **Compilación y distribución**
   - Sabores `dev`/`staging`/`prod` con `applicationId` y `API_BASE_URL`.
   - `versionName 1.0.0`, `versionCode 1`.
   - `keystore.properties` opcional: release firmado si existe, unsigned si no.
   - R8, `shrinkResources`, reglas ProGuard y verificación con
     `assembleProdRelease`.

2. **Seguridad**
   - `network_security_config` estricto; HTTP en claro solo en debug.
   - Token de diagnóstico por cabecera.
   - `FLAG_SECURE` en autenticación, emisión de API Key, secreto de webhook y
     detalle de API Key.
   - Portapapeles con autolimpieza y limpieza al salir.
   - Exclusión total de backup y transferencia.
   - `onTimeout` del servicio en primer plano.

3. **Operación**
   - Diagnóstico saneado con copia para soporte.
   - Telemetría de versión mediante `GET /api/v1/app/version`.
   - Documentación de antecedentes, batería, solución de problemas y guía de
     usuario en español.

4. **Pruebas**
   - 156 pruebas en `devDebug` y `prodRelease`.
   - Lint 0 errores / 110 warnings.
   - ⏳ Pruebas físicas y estabilidad prolongada según
     `ANDROID_STABILITY_TESTS.md`.