# Android App Links — JaquiSMS

El retorno del OAuth de GitHub llega por **App Link HTTPS verificado**:

```
https://api.jaquisms.jaquisoft.com/auth/mobile/callback?code=<code>&tx=<transactionId>&status=<estado>
https://api.jaquisms.jaquisoft.com/auth/mobile/callback?error=<CODE>&tx=<transactionId>
```

## AndroidManifest

En `MainActivity`, después del filtro LAUNCHER:

```xml
<intent-filter android:autoVerify="true">
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="https" />
    <data android:host="api.jaquisms.jaquisoft.com" />
    <data android:path="/auth/mobile/callback" />
</intent-filter>
```

`MainActivity.onNewIntent` reenvía `dataString` a `SocialAuthController`; en `onCreate`
se procesa `intent.dataString` por si la app se abrió desde el enlace.

## Digital Asset Links

Publicar en el dominio (backend, servidor estático del sitio):

```
https://api.jaquisms.jaquisoft.com/.well-known/assetlinks.json
```

Contenido:

```json
[{
  "relation": ["delegate_permission/common.handle_all_urls"],
  "target": {
    "namespace": "android_app",
    "package_name": "com.jaquisoft.jaquisms",
    "sha256_cert_fingerprints": [
      "AA:BB:...:<huella SHA-256 de la llave de debug>",
      "CC:DD:...:<huella SHA-256 de la llave de release>"
    ]
  }
}]
```

> En esta fase **no** se publicó `assetlinks.json` ni se registraron huellas reales;
> el archivo queda como plantilla y la verificación está ⏳.

## Obtener las huellas

Windows:

```powershell
.\gradlew.bat signingReport
```

Linux/macOS:

```bash
./gradlew signingReport
```

Para el keystore de release:

```bash
keytool -list -v -keystore release.jks -alias jaquisms
```

Usar el SHA-256 (no SHA-1) para `assetlinks.json`. Registrar debug, staging y release
según los certificados que realmente se distribuyan.

## Verificar

```bash
adb shell pm get-app-links com.jaquisoft.jaquisms
adb shell pm verify-app-links --re-verify com.jaquisoft.jaquisms
```

Estados esperados: `verified` para `api.jaquisms.jaquisoft.com`.

Prueba manual del enlace:

```bash
adb shell am start -a android.intent.action.VIEW \
  -d "https://api.jaquisms.jaquisoft.com/auth/mobile/callback?error=OAUTH_CANCELLED&tx=demo"
```

La app debe abrirse (no el navegador) y mostrar el error tipado.

## Defensa en profundidad

Aunque el App Link no esté verificado, `SocialAuthController.parseCallback` exige:

- esquema `https`;
- host igual al de `BuildConfig.OAUTH_ANDROID_RETURN_URL`;
- ruta `/auth/mobile/callback`.

Cualquier otro enlace se ignora sin efecto.

## Limitaciones actuales

- Sin `assetlinks.json` publicado, Android no vincula el dominio: el enlace puede abrir
  el navegador o un selector.
- Las huellas de release dependen del keystore del propietario (no incluido).
- `dev` apunta a `http://10.0.2.2:3100`, por lo que el retorno real requiere backend
  desplegado o un túnel HTTPS con el mismo host/patrón.