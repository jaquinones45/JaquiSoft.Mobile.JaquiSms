# Navigation redesign (Fase 10.5)

## Mapa anterior

```text
Bottom bar: Inicio | Historial | Integraciones | Ajustes
Inicio (Dashboard técnico)
Historial → detalle de mensaje
Integraciones → API Keys, webhooks, docs, ejemplos, dispositivos
Ajustes → perfil, cuenta, miembros, invitaciones, seguridad, dispositivos,
          gateway, remoto, consumo, pendientes, consentimiento, límites,
          URL API, banderas, diagnósticos, actualización
Pre-login: Onboarding informativo de 7 pasos
```

## Mapa nuevo

```text
Bottom bar: Inicio | Conexión | Ajustes

Inicio
 └─ Detalles del gateway (ruta secundaria)
 └─ Historial completo / detalle de mensaje
 └─ Dispositivos / registro

Conexión
 ├─ API Key principal (detalle) / crear / reemplazar
 ├─ Gestionar credenciales → Integraciones (rutas existentes)
 ├─ Guía de conexión (JaquiLead)
 └─ Opciones avanzadas de conexión → Ajustes → Opciones avanzadas

Ajustes
 ├─ Perfil, Seguridad, cerrar sesión
 ├─ Dispositivos, Gateway
 ├─ Apariencia, Idioma, Actualizaciones
 ├─ Ayuda y soporte
 └─ Opciones avanzadas
     ├─ Integraciones, prueba SMS, dispositivos, gateway, SMS remoto
     ├─ Webhooks, documentación API
     ├─ Cuenta, miembros, invitaciones, seguridad
     ├─ Consumo, pendientes, consentimiento
     ├─ Banderas, motor SMS, SIM, permisos
     ├─ Límites, retención, URL de API
     └─ Versión, actualización, borrar historial, diagnósticos
```

## Rutas

- `Routes.bottomBarRoutes = { HOME, CONNECTION, SETTINGS }` (antes 4).
- Nuevas rutas: `connection`, `advanced_settings`.
- Rutas existentes se conservan (`history`, `integrations`, `devices`,
  `api_key_*`, `webhooks`, `usage`, `pending`, `consent`, `diagnostics`,
  `remote_sms`, cuentas/seguridad, guía, docs, ejemplos).
- `API_KEY_CREATED` vuelve a `Conexión`; `WEBHOOK_SECRET` vuelve a `Webhooks`.
- El antiguo `OnboardingScreen` pre-login y su ruta fueron eliminados.
- El grafo autenticado sigue iniciando en `home`; el grafo de autenticación inicia
  siempre en Login.

## Compatibilidad

No se eliminaron destinos de funcionalidad. Cualquier enlace interno que apunte a
las rutas secundarias sigue funcionando; solo cambió la forma de llegar a ellas.
