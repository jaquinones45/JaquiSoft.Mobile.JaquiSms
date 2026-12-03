# Informe final del MVP — app Android

Fecha: 29 de noviembre de 2026

## 1. Rol de la app en el MVP

La app es el **emisor real** de SMS y el centro administrativo móvil. Recibe
trabajos del backend, envía con la SIM del usuario, reporta resultados y ofrece
dashboard, historial, integraciones, webhooks y diagnóstico.

## 2. Alcance entregado

- Onboarding, autenticación, verificación, recuperación y sesión segura.
- Cuentas multiusuario con selección y cambio.
- Registro de dispositivo, SIM/Dual SIM, permisos y diagnóstico.
- Gateway en foreground service, WebSocket con reconexión, heartbeat,
  WorkManager y recuperación.
- Motor local de SMS: segmentación, idempotencia, estados, callbacks y UNKNOWN
  sin reenvío automático.
- Envío remoto de trabajos y sincronización de resultados.
- Panel: resumen, consumo, historial, detalle, pendientes, dispositivos.
- Integraciones: API Keys, guía, ejemplos, documentación.
- Webhooks: creación, secreto one-shot, detalle y entregas.
- Consentimiento/supresiones, ajustes y límites.
- Release: flavors, R8, firma documentada y checklist.

## 3. Calidad medida

- 156 tests unitarios en `devDebug` y 156 en `prodRelease` (Robolectric).
- Lint: 0 errores, 110 warnings.
- `assembleDevDebug` y `assembleProdRelease` (R8 + shrink) OK.
- 36 archivos de pantalla Compose inventariados.

## 4. Seguridad

- Tokens en almacenamiento seguro; sin logs sensibles.
- `FLAG_SECURE` en 6 pantallas con secretos; portapapeles con limpieza.
- `usesCleartextTraffic=false`, network security config restrictiva,
  `allowBackup=false`.
- BootReceiver deshabilitado; sin evasión de restricciones.
- Diagnóstico saneado sin teléfonos, tokens ni contenido.

## 5. Distribución

- APK directo para piloto; Play interno opcional.
- Firma pendiente de keystore autorizado; hashes y verificación en
  `docs/production/ANDROID_DISTRIBUTION.md`.
- Actualización forzada vía `/api/v1/app/version` del backend.

## 6. Pendientes antes de producción

1. Keystore y APK/AAB firmado.
2. Pruebas en dispositivos reales (permisos, segundo plano, Doze).
3. Estabilidad 24/48/72 h.
4. Verificación de batería por fabricante.
5. Publicación y política de privacidad si se usa Play.

## 7. Fuera del MVP

iOS, frontend web, SDK, facturación, campañas, Firebase, proveedores externos
de SMS y lectura de SMS personales.

## 8. Clasificación

**READY_FOR_STAGING** (build interno), condicionado a firma y pruebas físicas
para piloto.