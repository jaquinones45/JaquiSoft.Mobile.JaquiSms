# Preparación para producción — app Android

Fecha: 29 de noviembre de 2026

## Clasificación (§64)

**READY_FOR_STAGING**

## Criterios

| Criterio | Estado | Evidencia |
|---|---|---|
| Compilación debug | ✅ | `assembleDevDebug` |
| Compilación release | ✅ | R8 + shrink |
| Tests dev | ✅ | 156/156 |
| Tests release | ✅ | 156/156 |
| Lint | ✅ | 0 errores, 110 warnings |
| Endurecimiento de pantallas | ✅ | `FLAG_SECURE` × 6 |
| Portapapeles seguro | ✅ | `SecureClipboard` |
| Sin cleartext / sin backup | ✅ | manifest + network config |
| Firma release | ⏳ | sin keystore autorizado |
| Pruebas físicas | ⏳ | sin hardware |
| Estabilidad 24/48/72 h | ⏳ | plan documentado |
| Batería por fabricante | ⏳ | guía documentada |
| Auditoría dinámica | ⏳ | no realizada |

## Condiciones para piloto

1. Keystore autorizado y artefacto firmado verificado con `apksigner`.
2. Instalación limpia y recorrido E2E en al menos 2 fabricantes.
3. Estabilidad 24 h mínima con gateway activo y 200 SMS simulados.
4. Confirmar consumo de batería aceptable.
5. Distribución por canal controlado con hash.

## Condiciones para producción

1. Estabilidad 72 h y pruebas de reinicio/Doze.
2. Revisión de permisos y texto de privacidad para Play (si aplica).
3. Monitoreo del backend y versión mínima configurada.
4. Proceso de actualización y soporte definidos.

## Riesgos

- Fabricantes agresivos con segundo plano.
- Firma no disponible aún.
- Sin evidencia física de estabilidad.
- Cambios futuros de Android que afecten servicios `dataSync`.

## Veredicto

La app está lista para **staging** y distribución interna. No se declara lista
para producción hasta completar firma, pruebas físicas y estabilidad
prolongada, con autorización del propietario.