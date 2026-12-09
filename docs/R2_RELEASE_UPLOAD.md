# Publicación de APK en R2

Este documento describe cómo subir el APK firmado, su checksum y los manifiestos que consume
la landing. La subida la ejecuta el titular desde su máquina; el repositorio no contiene
credenciales ni ejecuta publicaciones automáticas.

## Requisitos previos

1. **Keystore y `keystore.properties`** configurados según `../../JaquiSoft.Landing.JaquiSMS/docs/ANDROID_SIGNING.md`.
   `storeFile` debe apuntar a un `.jks` que exista; usa ruta absoluta con barras normales
   (`C:/Users/jaqui/keys/jaquisms-release.jks`) para evitar problemas de escapado.
   Sin firma, el script se detiene: nunca publica `app-prod-release-unsigned.apk`.
2. **Bucket R2** `jaquisoft-downloads` con la URL pública `r2.dev` habilitada (opción B).
3. **Token R2** con permiso Object Read & Write limitado a ese bucket. Se pasa solo por
   variables de entorno; nunca se escribe en el repo.
4. **Notas de versión reales** en dos archivos de texto, una viñeta por línea.
5. **Versión incrementada** en `app/build.gradle.kts`: `versionCode` debe ser mayor que
   cualquier publicación anterior y `versionName` no puede repetirse.

```text
# docs/releases/1.0.0.es.txt
Primera versión firmada de JaquiSMS Gateway.
Corrección del reintento cuando el dispositivo cambia de red.
```

```text
# docs/releases/1.0.0.en.txt
First signed release of JaquiSMS Gateway.
Fixed retry when the device changes network.
```

No se inventan notas ni versiones: el script toma versión y metadatos del APK real.

## Ejecución

### Comando recomendado (PowerShell)

`scripts/publish-release.mjs` arma todas las banderas por ti: toma la versión de
`app/build.gradle.kts`, usa `docs/releases/<versión>.es.txt` y `.en.txt`, valida que el APK
compilado coincida con la versión del proyecto y añade `--use-system-ca` a `NODE_OPTIONS`
para evitar el error TLS del antivirus.

```powershell
cd JaquiSoft.Mobile.JaquiSMS

$env:CLOUDFLARE_API_TOKEN = "<token>"
$env:CLOUDFLARE_ACCOUNT_ID = "<account-id>"

node scripts/publish-release.mjs              # reutiliza el APK ya compilado
node scripts/publish-release.mjs --build      # recompila y publica
node scripts/publish-release.mjs --dry-run    # ensayo sin subir nada
node scripts/publish-release.mjs --help
```

### Ejecución manual del script base

```bash
cd JaquiSoft.Mobile.JaquiSMS

export CLOUDFLARE_API_TOKEN="<token>"
export CLOUDFLARE_ACCOUNT_ID="<account-id>"

node scripts/publish-r2-release.mjs \
  --notes-es docs/releases/1.0.0.es.txt \
  --notes-en docs/releases/1.0.0.en.txt \
  --public-base-url "https://pub-<hash>.r2.dev"
```

En PowerShell usa `$env:CLOUDFLARE_API_TOKEN="..."` en lugar de `export`.

Para revisar sin subir nada:

```bash
node scripts/publish-r2-release.mjs \
  --notes-es docs/releases/1.0.0.es.txt \
  --notes-en docs/releases/1.0.0.en.txt \
  --public-base-url "https://pub-<hash>.r2.dev" \
  --dry-run
```

El modo `--dry-run` genera los manifiestos en `build/release/<version>/` e imprime los
comandos de Wrangler, pero no consulta el historial remoto ni sube objetos.

## Qué hace el script

1. Ejecuta `:app:assembleProdRelease` (salvo `--skip-build`).
2. Verifica la firma con `apksigner` y rechaza certificados de debug.
3. Lee paquete, `versionName`, `versionCode`, `minSdk` y arquitecturas con `aapt2`.
4. Calcula SHA-256 y tamaño reales.
5. Descarga `releases.json`, rechaza versiones repetidas y exige `versionCode` creciente.
6. Comprueba por HTTPS que la ruta del APK no exista (no se sobrescribe una versión).
7. Genera `latest.json`, `releases.json` y `JaquiSMS-<version>.apk.sha256`.
8. Sube en orden: APK → checksum → `releases.json` → `latest.json`, con los
   `Content-Type` y `Cache-Control` del contrato.
9. Verifica por HTTPS que `latest.json` y el APK respondan y coincidan con lo publicado.

## Rutas publicadas

```
jaquisms/latest.json
jaquisms/releases.json
jaquisms/releases/<version>/JaquiSMS-<version>.apk
jaquisms/releases/<version>/JaquiSMS-<version>.apk.sha256
```

## Seguridad

- El token y el keystore viven fuera del repositorio y del bucket.
- El script no imprime credenciales.
- Se niega a publicar builds `dev`, `staging`, sin firmar o firmados con debug.
- Una ruta `releases/<version>/` es inmutable: si hay un error, se publica otra versión.
- Los manifiestos se validan de nuevo en la landing con el schema Zod estricto.

## Después de publicar

La landing debe compilarse con el host público real:

```env
VITE_RELEASE_MANIFEST_URL=https://pub-<hash>.r2.dev/jaquisms/latest.json
VITE_RELEASE_HISTORY_URL=https://pub-<hash>.r2.dev/jaquisms/releases.json
VITE_DOWNLOAD_ALLOWED_HOSTS=pub-<hash>.r2.dev
```

Luego, rebuild y comprobar `/download` en el navegador y la instalación en un Android real
(ver `../../docs/SMS_PHYSICAL_TEST_PLAN.md` para el plan físico).
