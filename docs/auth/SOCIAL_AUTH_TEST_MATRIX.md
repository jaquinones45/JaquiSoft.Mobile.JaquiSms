# Matriz de pruebas — Autenticación social Android

Leyenda: ✅ ejecutado en este equipo · ⚠️ implementado sin verificación física · ⏳
pendiente de credenciales/dispositivo.

## Automatizadas (✅)

| Suite | Pruebas | Cubre |
| --- | --- | --- |
| `SocialAuthRepositoryTest` | 11 | providers, challenge, login social, registro pendiente, vinculación, replay, métodos, password setup, complete-registration, cancelar registro |
| `SocialAuthControllerTest` | 6 | callback con error, host ajeno, ruta ajena, sin `tx`, transacción desconocida, cancelar registro |

Comando:

```bash
JAVA_HOME=<jdk17> ./gradlew.bat testDevDebugUnitTest
```

Resultado real (2026-11-29): **173 pruebas / 35 suites / 0 fallos**.

## Compilación y lint (✅)

| Tarea | Resultado |
| --- | --- |
| `assembleDevDebug` | ✅ `app-dev-debug.apk` (~24.7 MB) |
| `assembleProdDebug` | ✅ |
| `assembleProdRelease` | ✅ unsigned (~3.9 MB) |
| `lintDevDebug` | ✅ 0 errores / 116 warnings (1 warning nuevo de CredentialManager, falso positivo documentado) |

## Manuales en dispositivo (⏳)

| # | Escenario | Pasos | Resultado esperado | Estado |
| --- | --- | --- | --- | --- |
| 1 | Google cuenta nueva | Login → Google → elegir cuenta sin registro | Pantalla completar registro → sesión | ⏳ |
| 2 | Google usuario existente | Login → Google con identidad vinculada | Entra directo al dashboard | ⏳ |
| 3 | Google correo de otra cuenta | Login → Google con correo ya registrado | `AUTH_ACCOUNT_LINK_REQUIRED` | ⏳ |
| 4 | Cancelar Google | Abrir selector y cancelar | `OAUTH_CANCELLED`, sin sesión | ⏳ |
| 5 | GitHub cuenta nueva | Registro → GitHub → autorizar | Registro (correo verificado) o verificación | ⏳ |
| 6 | GitHub correo privado | Cuenta GitHub con correo oculto | Pide correo + verificación | ⏳ |
| 7 | GitHub cancelar | Cancelar en la página de GitHub | `OAUTH_CANCELLED` | ⏳ |
| 8 | Revocación externa | Revocar app en GitHub/Google y reintentar | Error tipado, sin sesión fantasma | ⏳ |
| 9 | Cambio de correo | Cambiar correo en el proveedor y entrar | Identidad intacta, metadata actualizada | ⏳ |
| 10 | Vincular con contraseña | Métodos → Vincular → dialog reauth | `Linked` + recarga | ⏳ |
| 11 | Último método | Desvincular único método | `AUTH_LAST_METHOD_PROTECTION` | ⏳ |
| 12 | App Link | `adb shell am start` con callback de error | App abre y muestra error | ⏳ |
| 13 | Variantes | debug, staging, release | Mismo comportamiento; client ID correcto | ⏳ |

## Comandos de verificación manual

```bash
# App Links
adb shell pm get-app-links com.jaquisoft.jaquisms
adb shell pm verify-app-links --re-verify com.jaquisoft.jaquisms

# Callback simulado (debe abrir la app, no el navegador)
adb shell am start -a android.intent.action.VIEW \
  -d "https://api.jaquisms.jaquisoft.com/auth/mobile/callback?error=OAUTH_CANCELLED&tx=demo"

# Huellas para assetlinks.json
./gradlew signingReport
```

## Bloqueos

- Sin credenciales OAuth reales (Google client ID web + GitHub OAuth App).
- Sin `assetlinks.json` publicado ni huellas de release.
- Sin emulador con Play Services ni dispositivo físico disponibles en este entorno.

Por eso **no** se declara autenticación real verificada: solo implementación terminada y
pruebas automatizadas con proveedores simulados.