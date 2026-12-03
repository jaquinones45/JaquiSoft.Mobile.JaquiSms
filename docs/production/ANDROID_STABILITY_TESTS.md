# Pruebas de estabilidad Android

## Automatizadas (ejecutadas)

- Unitarias Robolectric: **156/156** en `devDebug` y `prodRelease`.
- Lint: 0 errores, 110 warnings (principalmente `NewApi`, tamaño de APK y
  recursos no usados).
- Compilación release con R8 y `shrinkResources`: OK.
- Pruebas de reconexión WebSocket y cola de trabajos: verdes en backend e2e.

## Plan de estabilidad prolongada (⏳ no ejecutado)

No hay dispositivo físico ni emulador disponible en este entorno, por lo que
las siguientes pruebas quedan pendientes de ejecución real.

### 24 horas

| Escenario | Criterio |
|---|---|
| Gateway activo, pantalla apagada | ≥ 95% de trabajos reclamados en < 60 s |
| Red intermitente (Wi-Fi ↔ datos) | Reconexión automática, sin duplicados |
| 200 SMS simulados | 0 crashes, memoria estable |
| Batería | Consumo razonable, sin wake-locks huérfanos |

### 48 horas

| Escenario | Criterio |
|---|---|
| Reinicio del teléfono | Gateway deshabilitado por diseño; usuario reactiva |
| Matar app desde recientes | Sin trabajos perdidos; reclamo al reabrir |
| Cambio de SIM/horario | Selector de SIM consistente |
| Doze profundo | Recuperación al desbloquear |

### 72 horas

| Escenario | Criterio |
|---|---|
| Carga sostenida (10 SMS/min) | Sin fugas de memoria ni ANR |
| Actualización de la app (mismo versionCode no) | Datos preservados |
| WebSocket caído 1 h | Sin mensajes duplicados; backlog recuperado |

## Instrumentos sugeridos

- `adb shell dumpsys meminfo com.jaquisms` → memoria.
- `adb shell dumpsys batterystats` → consumo.
- Logcat filtrado por `JaquiSMS`.
- Métricas del backend (`/api/v1/health/ready`, dashboard).

## Cómo reportar

Registrar: modelo, versión de Android, fabricante, duración, escenario,
métricas y capturas de diagnóstico. Marcar como ⏳ hasta tener evidencia real.