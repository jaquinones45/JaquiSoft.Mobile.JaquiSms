# Solución de problemas Android

## La app no recibe trabajos

1. Confirmar en Diagnóstico: *Internet* conectado y *WebSocket* conectado.
2. Verificar que el gateway esté activo (motor “En ejecución”).
3. Revisar la notificación persistente.
4. Desactivar optimización de batería.
5. Comprobar que el backend tenga el dispositivo `ACTIVE` y `gatewayEnabled`.
6. Revisar `/api/v1/dashboard/devices`.

## No se puede enviar SMS

- Permiso `SEND_SMS` denegado → conceder en Ajustes.
- Sin SIM disponible o SIM seleccionada inválida → elegir SIM.
- Límite diario/mensual alcanzado → ver uso en el panel.
- Modo avión o sin cobertura → restaurar red.

## WebSocket se desconecta

- Cambio de red: la app reintenta automáticamente.
- Token de dispositivo revocado → volver a iniciar sesión/vincular.
- Backend caído → revisar health del API.
- Proxy/firewall bloqueando WSS → permitir el dominio.

## El backend responde 401/403

- `INVALID_API_KEY`: clave incorrecta, ambiente equivocado o revocada.
- `API_KEY_REVOKED`: recrear la clave y actualizar la integración.
- `SMS_EXECUTION_NOT_AUTHORIZED`: el dispositivo no está autorizado para el
  trabajo (clave origen revocada, gateway deshabilitado o trabajo expirado).
- `DEVICE_REVOKED`: volver a registrar el dispositivo.

## Mensajes en UNKNOWN

Estado indeterminado: el SMS pudo haberse enviado o no. **No se reenvía
automáticamente.** Abrir el detalle y verificar con el destinatario; documentar
el caso según el runbook `SMS_UNKNOWN`.

## El APK no instala

- “App no instalada”: desinstalar una versión con otra firma.
- Android muy antiguo: requiere 8.0+.
- Almacenamiento insuficiente.
- Restricción de instalación de origen desconocido.

## Diagnóstico

Pantalla de Diagnóstico → botón **Copiar diagnóstico**: genera un texto
saneado (sin teléfonos, tokens ni contenido de SMS) que el usuario puede enviar
a soporte.

## Restricciones

- No evadir políticas de fabricante ni de operador.
- No solicitar permisos innecesarios.
- El soporte nunca pide contraseñas ni API keys.