# Checklist de release Android

## Antes de compilar

- [ ] `versionCode` incrementado y `versionName` actualizado.
- [ ] `API_BASE_URL` correcto para el ambiente.
- [ ] Sin claves ni secretos en el código.
- [ ] Sin Firebase ni SDKs de terceros para SMS.
- [ ] Strings en `es` y `en` actualizados.

## Calidad

- [ ] `testDevDebugUnitTest` en verde.
- [ ] `testProdReleaseUnitTest` en verde.
- [ ] `lintProdRelease` sin errores.
- [ ] `assembleDevDebug` y `assembleProdRelease` OK.
- [ ] R8/shrink sin warnings críticos.

## Seguridad

- [ ] `usesCleartextTraffic=false`.
- [ ] Network security config restrictiva.
- [ ] `FLAG_SECURE` en pantallas con secretos.
- [ ] Portapapeles con limpieza automática.
- [ ] `allowBackup=false` y reglas de extracción.
- [ ] BootReceiver deshabilitado.

## Firma y artefactos

- [ ] Keystore autorizado disponible o release unsigned documentado.
- [ ] APK/AAB firmados verificados con `apksigner`.
- [ ] SHA-256 registrado.

## Pruebas

- [ ] Instalación limpia en dispositivo de prueba.
- [ ] Registro, verificación y login.
- [ ] Permisos de SMS y teléfono.
- [ ] Gateway activo y reclamo de trabajo.
- [ ] Envío y confirmación de resultado.
- [ ] Diagnóstico y copia saneada.
- [ ] Desactivar batería y reinicio.

## Distribución

- [ ] Notas de versión.
- [ ] Canal de entrega seguro.
- [ ] Actualización de `/api/v1/app/version` si cambia el mínimo.
- [ ] Soporte informado.

## Cierre

- [ ] Marcar evidencias reales; lo no probado queda ⏳.
- [ ] Archivar artefactos y hashes.
- [ ] Confirmar que no se habilitó envío real sin autorización.