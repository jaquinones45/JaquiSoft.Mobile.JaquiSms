# Release Android

## Configuración

- `applicationId`:
  - `dev` → `com.jaquisoft.jaquisms.dev`
  - `staging` → `com.jaquisoft.jaquisms.staging`
  - `prod` → `com.jaquisoft.jaquisms`
- `versionName 1.0.0`, `versionCode 1`.
- `minSdk 26`, `targetSdk 35`, JDK 17.
- `API_BASE_URL`:
  - dev → `http://10.0.2.2:3100/`
  - staging → `https://staging-api.jaquisms.jaquisoft.com/`
  - prod → `https://jaquisms.api.jaquisoft.com/`

## Build local

```bash
JAVA_HOME="C:/Users/jaqui/.jdks/jdk-17.0.21.1+2" ./gradlew.bat \
  :app:assembleDevDebug :app:testDevDebugUnitTest \
  -ProbolectricDeps="C:/Users/jaqui/.robolectric" --console=plain
```

Release:

```bash
./gradlew.bat :app:assembleProdRelease :app:testProdReleaseUnitTest :app:lintProdRelease
```

Sin `keystore.properties` el APK de release sale **unsigned**; es lo esperado
hasta que exista un keystore autorizado.

## Resultados actuales

- `assembleDevDebug`: ✅.
- `testDevDebugUnitTest`: ✅ 156/156.
- `assembleProdRelease` con R8 y `shrinkResources`: ✅.
- `testProdReleaseUnitTest`: ✅ 156/156.
- `lintProdRelease`: ✅ 0 errores, 110 warnings.

## Artefactos

- `app/build/outputs/apk/dev/debug/app-dev-debug.apk`
- `app/build/outputs/apk/prod/release/app-prod-release-unsigned.apk`
- AAB firmado cuando exista keystore (`bundleProdRelease`).

## Versionado y actualización

Cada release incrementa `versionCode`. El backend expone
`GET /api/v1/app/version` con `latestVersionCode`,
`minimumSupportedVersionCode` y `updateRequired`; la app compara su versión y,
si está por debajo del mínimo, bloquea operaciones hasta actualizar.

Para crear la versión automáticamente solo cuando hay cambios en las fuentes,
usa `scripts/bump-version-if-changed.mjs` (ver
[AUTO_VERSIONING.md](../AUTO_VERSIONING.md)). No publica: la publicación sigue
en `scripts/publish-release.mjs`.

## Notas

- No integrar Firebase (restricción del producto).
- No usar proveedores externos de SMS.
- La app es la única emisora de SMS; el backend no envía.