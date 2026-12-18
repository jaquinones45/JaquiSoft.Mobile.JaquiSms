# Creación de API Keys (Android)

## Wizard de 5 pasos

`features/integrations/ApiKeyWizardScreen` + `ApiKeyWizardViewModel`.

1. **General**: nombre, descripción, entorno `LIVE`/`TEST` con advertencia de que
   TEST nunca envía SMS reales. Sugerencias: JaquiLead, JaquiPos, JaquiBot.
2. **Dispositivos**: `ALL` o `SELECTED`; selección de dispositivos y SIMs.
3. **Permisos**: los 7 scopes son seleccionables (`integration:validate`,
   `devices:read`, `devices:status`, `sms:send`, `sms:read`, `sms:cancel`,
   `usage:read`); no hay scopes reservados en la app.
4. **Límites**: segmentos diarios/mensuales, RPM, países ISO, expiración.
5. **Confirmar**: resumen y **Generar API Key**.

Validaciones locales: nombre obligatorio, al menos un scope, al menos un
dispositivo si el modo es `SELECTED`, límites numéricos positivos, países de dos
letras y fecha `YYYY-MM-DD` (se envía como `T23:59:59.000Z`).

## Pantalla "Tu API Key está lista"

`ApiKeyCreatedScreen` + `ApiKeyCreatedViewModel` + `ApiKeySecretStore`.

- `FLAG_SECURE` mientras está visible (`SecureWindowEffect`).
- Advertencia textual exacta: *"Por seguridad, esta clave solamente se mostrará
  completa una vez. Guárdala en un lugar seguro."*
- Muestra nombre, entorno, URL de la API, Device ID, SIM opcional y la clave
  completa (seleccionable, monoespaciada).
- Copia **manual**: API Key, JSON de configuración, URL, Device ID. El portapapeles
  marca los secretos como sensibles en Android 13+. No hay copia automática, ni
  correo, ni guardado en archivos.
- JSON: `{"provider":"jaquisms","baseUrl":...,"apiKey":...,"deviceId":...,"simId":...}`.
- Checkbox de confirmación obligatorio para continuar.
- Al salir (Continuar o atrás) `ApiKeySecretStore.clear()`: la clave completa deja
  de estar disponible y el JSON ya no se puede reconstruir. Sin persistencia en
  Room, DataStore ni `SavedStateHandle`.

## Listado, detalle y rotación

- **Integraciones**: claves del dispositivo seleccionado con nombre, prefijo
  enmascarado, `LIVE`/`TEST`, estado, dispositivos, creación y último uso; acciones
  crear, detalle, pausar/reanudar, rotar y revocar.
- **Detalle** (`ApiKeyDetailScreen`): metadatos, scopes, dispositivos, límites,
  actividad reciente y edición de nombre/descripción/scopes. **No existe botón de
  recuperación** de la clave.
- **Rotar** (desde lista o detalle): emite un secreto nuevo, lo entrega al
  `ApiKeySecretStore` y navega a la pantalla de clave creada. El anterior queda
  inválido.
- **Revocar**: confirmación explícita; irreversible.

## Seguridad

- Las pantallas de administración usan User Token; la API Key nunca se usa para
  administrar la cuenta ni otras claves.
- Un rol sin `api_keys:manage` ve solo lectura con aviso traducido.
- La app nunca escribe la clave completa en logs ni en estado persistente.
