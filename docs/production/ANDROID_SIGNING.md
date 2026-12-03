# Firma de Android

## Estado actual

No existe un keystore de producción autorizado en este entorno. Por diseño, el
release se compila sin firma (`app-prod-release-unsigned.apk`). **No se creó ni
se usó un keystore improvisado**: la firma requiere decisión y custodia del
propietario.

## Creación del keystore (propietario)

```bash
keytool -genkeypair -v \
  -keystore jaquisms-release.jks \
  -alias jaquisms \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storetype PKCS12
```

Requisitos:

- Guardar el `.jks` fuera del repositorio y con respaldo seguro.
- Registrar contraseñas en el gestor de secretos (nunca en Git).
- Anotar el `alias` y las fechas; perder el keystore impide actualizar la app
  en Play (con Play App Signing la clave de carga también es crítica).

## Configuración local

```bash
cp keystore.properties.example keystore.properties
# Editar storeFile, storePassword, keyAlias, keyPassword
```

`app/build.gradle.kts` solo crea `signingConfigs.release` si el archivo existe;
en caso contrario el release queda unsigned.

## CI

`android-release.yml` requiere estos secretos del repositorio:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

El workflow decodifica el keystore, escribe `keystore.properties`, compila AAB
y APK firmados, los sube como artefactos y elimina el material de firma. No
publica en Play automáticamente.

## Verificación de un APK

```bash
apksigner verify --print-certs app-prod-release.apk
```

## Rotación y pérdida

- Play App Signing permite rotar la clave de carga sin perder la app.
- Si se distribuye APK directo y se pierde la clave, no se podrá actualizar la
  instalación existente; se requerirá desinstalar/reinstalar y comunicar.
- Ante sospecha de filtración, ver runbook `CREDENTIAL_COMPROMISE` del backend.