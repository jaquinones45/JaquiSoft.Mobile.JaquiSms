# Distribución de Android

## Canales

1. **APK directo (recomendado para MVP)**: entrega controlada a clientes
   piloto, con verificación de hash y firma.
2. **Google Play (interno/cerrado)**: requiere cuenta de desarrollador,
   política de privacidad y ficha de la app. No implementado automáticamente.

## Reglas del producto

- Sin Firebase.
- Sin proveedores externos para enviar SMS.
- La app no lee SMS personales; solo envía y observa sus propios resultados.

## Preparación del artefacto

```bash
./gradlew.bat :app:bundleProdRelease   # AAB para Play
./gradlew.bat :app:assembleProdRelease # APK directo
```

Con `keystore.properties` presente, ambos salen firmados. Verificar:

```bash
apksigner verify --print-certs app/build/outputs/apk/prod/release/app-prod-release.apk
sha256sum app/build/outputs/apk/prod/release/app-prod-release.apk
```

## Entrega a clientes

- Publicar el APK en un canal autenticado (no enlaces públicos abiertos).
- Entregar el SHA-256 por un canal separado.
- Indicar `versionCode` y requisitos (Android 8.0+).
- Instruir sobre permisos, batería y gateway.

## Actualizaciones

- Incrementar `versionCode`.
- Actualizar el endpoint `/api/v1/app/version`; si el mínimo sube, las versiones
  antiguas quedan bloqueadas.
- Comunicar cambios y riesgos (por ejemplo, cambios de permisos).

## Play Store (si se decide)

1. Cuenta de desarrollador y verificación.
2. Ficha: nombre, descripción, capturas, política de privacidad.
3. Clasificación de contenido y seguridad de datos (SMS, teléfono).
4. Play App Signing activado.
5. Prueba interna → cerrada → producción escalonada.

## Restricciones

- No prometer envío en segundo plano sin restricciones del fabricante.
- No evadir limitaciones de Android ni de operadores.
- La distribución debe respetar las políticas de uso de SMS.