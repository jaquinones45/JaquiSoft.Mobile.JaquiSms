# Versionado automático

En GitHub, cada push a `develop` inicia **android-develop-release**. La primera
ejecución genera `1.0.5` con `versionCode 6`. Cada ejecución nueva suma uno al
parche y al código de versión. Al reintentar una ejecución se conserva la versión
asignada. El cálculo solo cambia los archivos del runner.

En la ejecución de GitHub Actions, **Artifacts** contiene el APK y el AAB de
producción firmados, `SHA256SUMS`, `release.json` con el commit de origen y las
notas ES/EN de esa versión si ya están en el repositorio. Se usan los cuatro
[secretos de firma Android](production/ANDROID_SIGNING.md#ci) del repositorio.
Las etiquetas `v*` y el disparo manual de **android-release** usan la versión
del checkout.

Para publicar en R2, descarga el artefacto de GitHub Actions y prepara
`docs/releases/<versión>.es.txt` y `.en.txt`. Desde el repositorio móvil, usa la
versión y la ruta del APK descargado:

```powershell
node scripts/publish-release.mjs 1.0.5 --apk "C:/ruta/JaquiSMS-1.0.5.apk" --dry-run
```

Si el ensayo valida el APK, repite el comando sin `--dry-run` con las credenciales
de R2 configuradas. Cuando una versión depende de cambios en la API, comprueba
el backend antes de distribuirla. El publicador comprueba la versión y la firma
del APK, y rechaza códigos menores o iguales al último publicado.

## Versionado local

`scripts/bump-version-if-changed.mjs` revisa si las fuentes de la app cambiaron
desde la última versión registrada y, solo si cambió algo, incrementa
`versionCode` (+1) y el último número de `versionName` (1.0.2 → 1.0.3).

No publica ni sube nada: eso sigue siendo `scripts/publish-release.mjs`, que
exige tu token de R2.

## Qué compara

- Todo `app/src/main`.
- `app/build.gradle.kts` (ignorando las líneas `versionCode`/`versionName`).
- `app/proguard-rules.pro`, `build.gradle.kts`, `settings.gradle.kts`,
  `gradle/libs.versions.toml` y `gradle/wrapper/gradle-wrapper.properties`.

La huella SHA-256 se guarda en `docs/releases/version-state.json` con la versión
y el commit (`gitHead`) del momento. Ese archivo debe acompañar al repo para que
el equipo comparta la misma línea base.

## Uso (PowerShell)

```powershell
cd C:\Users\jaqui\OneDrive\Documentos\JaquiSoft\Apps\JaquiSms\JaquiSoft.Mobile.JaquiSMS
$env:JAVA_HOME = "C:\Users\jaqui\.jdks\jdk-17.0.21.1+2"

node scripts\bump-version-if-changed.mjs --dry-run   # muestra qué haría
node scripts\bump-version-if-changed.mjs             # incrementa si hay cambios
node scripts\bump-version-if-changed.mjs --build     # además compila prodRelease
node scripts\bump-version-if-changed.mjs --force     # incrementa aunque no haya cambios
node scripts\bump-version-if-changed.mjs --init      # solo registra línea base
```

Resultado esperado:

- **Sin cambios:** no toca la versión y termina con código 0.
- **Con cambios:** reescribe `app/build.gradle.kts`, actualiza
  `version-state.json`, avisa si faltan `docs/releases/<versión>.es.txt` y
  `.en.txt`, y recuerda los siguientes pasos del release.
- **`--build`:** ejecuta `:app:assembleProdRelease` (firmado si existe
  `keystore.properties`). Si estás en Windows y R8 falla por bloqueo de
  archivos de OneDrive, ejecuta antes `.\gradlew.bat --stop`.

## Flujo de compilación local

1. `node scripts\bump-version-if-changed.mjs` al terminar cambios de la app.
2. Escribir las notas ES/EN de la versión nueva.
3. `.\gradlew.bat :app:testProdReleaseUnitTest :app:lintProdRelease`
4. `node scripts\publish-release.mjs --dry-run` y luego sin `--dry-run` con tu
   `CLOUDFLARE_API_TOKEN` (esto lo ejecuta el titular).

Si publicaste sin correr el script (por ejemplo, subiste la versión a mano),
ejecuta `--init` para alinear la línea base con la versión actual.

Usa la numeración de **android-develop-release** para las publicaciones de
`develop`. Una publicación manual que adelante el código exigirá alcanzar un
código mayor antes de volver a publicar un artefacto de GitHub Actions.
