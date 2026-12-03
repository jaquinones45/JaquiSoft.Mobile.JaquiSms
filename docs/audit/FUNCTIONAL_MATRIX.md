# Matriz funcional Android — JaquiSMS

Leyenda: ✅ implementado y probado (Robolectric/compilación) · ⚠️ parcial ·
⏳ requiere dispositivo físico.

| # | Función | Estado | Evidencia |
|---|---|---|---|
| 1 | Onboarding 7 pasos | ✅ | `OnboardingScreen`, tests |
| 2 | Registro / verificación / login / recuperación | ✅ | `features/auth` |
| 3 | Sesión segura con refresh | ✅ | `SecureTokenStorage` |
| 4 | Selección y cambio de cuenta | ✅ | `AccountSelectionScreen` |
| 5 | Dashboard (resumen, uso, actividad) | ✅ | `DashboardScreen` |
| 6 | Consumo por día/dispositivo/SIM/clave | ✅ | `UsageScreen` |
| 7 | Historial, búsqueda y filtros | ✅ | `HistoryScreen` |
| 8 | Detalle de mensaje y timeline | ✅ | `MessageDetailScreen` |
| 9 | Pendientes | ✅ | `PendingScreen` |
| 10 | Envío local de SMS | ✅ | motor phase02 |
| 11 | Envío remoto (jobs) | ✅ | `RemoteSmsScreen` |
| 12 | Permisos SMS/teléfono y SIM | ✅ | `core/permissions` |
| 13 | Gateway foreground service | ✅ | `FOREGROUND_SERVICE` |
| 14 | WebSocket, reconexión y heartbeat | ✅ | tests ws |
| 15 | WorkManager y recuperación | ✅ | tests recovery |
| 16 | Diagnóstico y copia saneada | ✅ | `DiagnosticsScreen` |
| 17 | API Keys (crear/ver/revocar) | ✅ | wizard + detalle |
| 18 | Webhooks (crear/ver/entregas) | ✅ | `features/webhooks` |
| 19 | Consentimiento y supresiones | ✅ | `ConsentScreen` |
| 20 | Ajustes, límites, batería | ✅ | `SettingsScreen` |
| 21 | Seguridad: FLAG_SECURE y portapapeles | ✅ | 6 pantallas + `SecureClipboard` |
| 22 | Flavors dev/staging/prod | ✅ | Gradle |
| 23 | Release R8 + shrink | ✅ | `assembleProdRelease` |
| 24 | Firma de release | ⚠️ | unsigned sin keystore autorizado |
| 25 | Pruebas en dispositivo real | ⏳ | sin hardware |
| 26 | Estabilidad 24/48/72 h | ⏳ | plan en `docs/production` |

## Fuera del MVP

- iOS, frontend web, SDK, facturación, campañas, Firebase.
- Lectura de SMS personales o evasión de restricciones del sistema.