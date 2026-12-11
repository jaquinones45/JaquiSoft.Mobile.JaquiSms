# Simplified UI (Fase 10.5)

## Objetivo

JaquiSMS es un **gateway de SMS + proveedor de credenciales** para JaquiLead. La app
deja de comportarse como un panel administrativo completo y muestra solo lo necesario
para: conectar el teléfono, activar el gateway y obtener la credencial.

## Estructura visible

| Nivel | Contenido |
| --- | --- |
| Navegación principal | 3 pestañas: `Inicio`, `Conexión`, `Ajustes` |
| Inicio | Estado del gateway, una acción principal, dispositivo/SIM/permisos, SMS de hoy, pendientes, actividad reciente |
| Conexión | Credencial principal, Device ID, API Key enmascarada, SIM, reemplazar/crear credencial, guía JaquiLead |
| Ajustes | Cuenta, dispositivo, aplicación (tema/idioma), actualizaciones, ayuda, opciones avanzadas |

Todo lo demás (historial completo, integraciones, dispositivos, webhooks, consumo,
consentimiento, diagnósticos, límites, URL de API, banderas) vive en rutas secundarias
o en **Ajustes → Opciones avanzadas**. Ninguna capacidad operativa fue eliminada.

## Principios aplicados

- Una acción primaria por pantalla (activar, pausar, reintentar, conceder permisos,
  elegir SIM, registrar, crear credencial).
- Cero métricas técnicas en Inicio (sin latencia, heartbeat, ID de conexión, versiones
  de protocolo, logs, Redis/BullMQ).
- Estados técnicos traducidos a lenguaje de usuario por
  `features/home/HomeGatewayPresentation.kt`; el dominio conserva los estados reales.
- Nunca se muestra "Gateway activo" si el teléfono no puede enviar (sin permisos,
  sin SIM, sin telefonía, dispositivo revocado o pausado).
- Valores por defecto seguros y automáticos: nombre de dispositivo desde `Build.MODEL`,
  SIM por defecto del sistema, credencial `JaquiLead` con scopes mínimos.
- Divulgación progresiva: lo avanzado sigue disponible, pero no compite con la tarea
  principal.

## Pantallas antes / después

- Antes: 4 pestañas (Inicio, Historial, Integraciones, Ajustes), ~35 destinos y un
  asistente pre-login de 7 pasos informativos.
- Después: 3 pestañas, ~35 destinos conservados como rutas secundarias, asistente
  pre-login eliminado y onboarding post-login de 3 pasos reutilizable.
- Pantallas nuevas de presentación: `HomeScreen`, `ConnectionScreen`,
  `AdvancedSettingsScreen`, `SetupWizardScreen`, `ConnectionViewModel`,
  `SetupWizardViewModel`, `HomeGatewayPresentation`.

## Componentes reutilizados

`ScreenTitle`, `SectionCard`, `StatusRow`, `StatusChip`, `MetricTile`, `PrimaryActionButton`,
`InfoRow`, `EmptyState`, `LoadingState`, `Spacing`, `StatusTone`, `SecureWindowEffect`,
`SecureClipboard`, `ApiKeySecretStore`, `GatewayManager`, `DeviceContextManager`,
`SmsPermissionManager`, `SimProvider`, `SettingsRepository`.
