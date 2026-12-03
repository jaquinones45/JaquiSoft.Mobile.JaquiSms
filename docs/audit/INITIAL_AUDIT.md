# Auditoría inicial Android — Fase 09

Fecha: 2026-11-29
Alcance: aplicación `JaquiSoft.Mobile.JaquiSMS` (Compose M3, Hilt, Room v5,
WorkManager, foreground service `dataSync`, targetSdk 35, minSdk 26).

## Línea base

- 156 pruebas unitarias/Robolectric en verde y APK debug compilable.
- Sin sabores de compilación, sin versión de producción real y sin firma.
- `release` sin `isMinifyEnabled` ni `isShrinkResources`.
- `usesCleartextTraffic` y configuración de red heredados.
- `FLAG_SECURE` solo en las pantallas que emiten secretos.
- Secretos copiados al portapapeles sin caducidad.
- Servicio en primer plano sin manejo de `onTimeout` (Android 14+).
- Sin workflows de CI para Android.

## Hallazgos

| Severidad | Cantidad | Ejemplos |
| --- | --- | --- |
| CRITICAL | 3 | Release sin minificar/firmar; sin sabores ni versión de producción; sin estrategia de distribución |
| HIGH | 6 | HTTP en claro permitido; token WS en URL; portapapeles sin autolimpieza; `FLAG_SECURE` incompleto; respaldo de datos no excluido; FGS sin `onTimeout` |
| MEDIUM | 6 | Sin CI Android; sin verificación de release; diagnóstico sin copia saneada; sin `keystore.properties.example`; sin reglas ProGuard específicas; sin documentación de release |
| LOW | 4 | Warnings de deprecación Compose; 110 warnings de Lint; BootReceiver deshabilitado; iconos no auto-mirrored |
| INFORMATIONAL | 3 | Sin dispositivo físico; estabilidad 24/48/72 h pendiente; sin keystore autorizado |

Detalle y estado en [`ISSUES_REGISTER.md`](./ISSUES_REGISTER.md). Plan en
[`REMEDIATION_PLAN.md`](./REMEDIATION_PLAN.md).

## Conclusión

La app era funcional pero no distribuible: el artefacto de release no era
publicable ni seguro por defecto. La fase 09 agregó sabores, versión, firma
condicional, R8, red estricta, endurecimiento de secretos, exclusión de
respaldo y pipelines de compilación/seguridad.