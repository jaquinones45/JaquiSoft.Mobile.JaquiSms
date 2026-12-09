# Actualizaciones dentro de la app

La app distribuye sus APK por R2 (no hay Play Store), así que incluye su propio actualizador:
consulta el manifiesto público, compara versiones y guía al usuario para instalar el APK nuevo.

## Flujo

1. **Manifiesto**: `https://pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev/jaquisms/latest.json`
   (generado por `scripts/publish-r2-release.mjs`). Campo relevante: `versionCode`.
2. **Consulta**: al abrir la app y desde **Ajustes → Buscar actualizaciones**. La consulta
   automática se limita a una vez cada 24 h; la manual no tiene límite.
3. **Comparación**: `latest.versionCode > BuildConfig.VERSION_CODE`. Si no hay versión nueva,
   Ajustes muestra "Tienes la última versión".
4. **Descarga**: botón "Descargar e instalar" → `DownloadManager` descarga el APK en
   `Android/data/com.jaquisoft.jaquisms/files/Download/updates/` con notificación del sistema.
   El diálogo muestra el progreso.
5. **Verificación**: al terminar, se calcula el SHA-256 del archivo y se compara con
   `sha256` del manifiesto. Si no coincide, el archivo se elimina y se muestra error.
6. **Instalación**: intent `ACTION_VIEW` con URI de `FileProvider`
   (`${applicationId}.updates`). Android siempre pide confirmación al usuario.
   Si "instalar apps desconocidas" está deshabilitado, se abre
   `ACTION_MANAGE_UNKNOWN_APP_SOURCES` para el paquete y el diálogo explica el paso.

## Seguridad

- Solo se aceptan URLs HTTPS del host R2 oficial (`UpdatePolicy.TRUSTED_HOSTS`); el manifiesto
  y el APK se validan contra esa lista antes de usarse.
- El manifiesto debe traer `version`, `versionCode > 0`, `downloadUrl` confiable y un
  `sha256` hex de 64 caracteres; si no, se descarta.
- La descarga queda verificada por checksum; un archivo corrupto o manipulado no se instala.
- `REQUEST_INSTALL_PACKAGES` es necesario para actualizar un APK sideloaded; no se usa para
  instalar nada distinto de la propia app. La app no está en Play Store, por lo que la política
  de Play sobre este permiso no aplica.
- No se desactiva TLS ni se acepta cleartext.

## Restricciones

- `UpdateManager` solo se activa en el flavor `prod` (`BuildConfig.FLAVOR == "prod"`);
  `dev`/`staging` no consultan ni ofrecen actualizaciones porque tienen otro `applicationId`.
- "Más tarde" oculta el aviso; la próxima consulta automática (tras 24 h) o el botón manual
  vuelven a mostrarlo.
- Si el proceso muere durante la descarga, al reabrir se retoma el `downloadId` guardado y se
  verifica el archivo antes de instalarlo.

## Archivos

| Archivo | Rol |
| --- | --- |
| `core/update/UpdateManifest.kt` | DTO de `latest.json` |
| `core/update/UpdatePolicy.kt` | Lista blanca, formato SHA-256, throttle y verificación |
| `core/update/UpdateManifestClient.kt` | Consulta HTTPS del manifiesto |
| `core/update/UpdateManager.kt` | Estado, descarga, checksum e intent de instalación |
| `features/update/UpdateDialog.kt` | Diálogo de versión disponible / descarga / instalar / error |
| `MainViewModel.kt` / `MainActivity.kt` | Chequeo al abrir y diálogo global |
| `SettingsViewModel.kt` / `SettingsScreen.kt` | Botón "Buscar actualizaciones" y estado |
| `res/xml/update_paths.xml` + `FileProvider` | URI de contenido para el instalador |

## Pruebas

- Unitarias: `UpdateManifestTest` y `UpdatePolicyTest` (parseo, throttle, lista blanca,
  checksum). Forman parte de `:app:testProdReleaseUnitTest`.
- Física (⏳): descarga real, permiso de "apps desconocidas", instalación sobre la versión
  anterior y actualización de datos conservados.
