# Guía de usuario — JaquiSMS Gateway

## 1. Qué es JaquiSMS

JaquiSMS Gateway convierte tu teléfono Android en un gateway de SMS para tus
sistemas (por ejemplo, tu CRM). Tú envías la orden desde una integración; el
teléfono envía el SMS real y reporta el resultado. El servidor nunca envía SMS.

## 2. Requisitos

- Android 8.0 o superior.
- Una SIM con saldo/plan de SMS.
- Conexión a internet estable.
- Una cuenta JaquiSMS verificada.

## 3. Instalación

1. Instala el APK entregado por JaquiSoft (canal oficial).
2. Abre la app y crea tu cuenta o inicia sesión.
3. Verifica tu correo con el código recibido.

## 4. Vincular tu teléfono como gateway

1. En la app, abre la sección **Dispositivos**.
2. Registra el teléfono con un nombre reconocible.
3. Concede permisos de **SMS** y **Teléfono** cuando se soliciten.
4. Selecciona la SIM que deseas usar.
5. Activa el **gateway**: verás una notificación fija mientras está activo.
6. Desactiva la optimización de batería para JaquiSMS (ver sección 8).

## 5. Enviar un SMS

Los envíos se inician desde tu integración usando una **API Key**:

```bash
curl -X POST https://api.jaquisms.jaquisoft.com/api/v1/sms/send \
  -H "X-API-Key: TU_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{
    "deviceId": "jqs_dev_...",
    "phoneNumber": "+573001112233",
    "message": "Hola, tu pedido está en camino",
    "externalId": "pedido-1234"
  }'
```

La respuesta `202` devuelve un `messageId`. Consulta el estado:

```bash
curl https://api.jaquisms.jaquisoft.com/api/v1/sms/MESSAGE_ID \
  -H "X-API-Key: TU_API_KEY"
```

Estados frecuentes: `QUEUED`, `WAITING_FOR_DEVICE`, `ACCEPTED`, `SENDING`,
`SENT`, `DELIVERED`, `FAILED`, `CANCELLED`, `EXPIRED`, `UNKNOWN`.

## 6. Integraciones y API Keys

- En la app: **Integraciones → API Keys**.
- Crea una clave por sistema; guarda el valor una sola vez, se muestra en
  pantalla protegida.
- Usa ambientes separados: `SANDBOX` para pruebas, `LIVE` para producción.
- Limita permisos y, si aplica, restringe a un dispositivo.
- Revoca una clave de inmediato si se filtra.

## 7. Webhooks

Puedes recibir avisos de entrega en tu servidor. Configura la URL y el secreto;
cada entrega incluye la cabecera `x-jaquisms-signature` con formato
`v1=HMAC-SHA256`. Verifica la firma antes de confiar en el evento. Los eventos
se reintentan con retroceso; los fallos quedan visibles en el panel.

## 8. Batería y segundo plano

Android puede suspender apps. Para mayor disponibilidad:

1. Ajustes → Batería → JaquiSMS → **Sin restricciones**.
2. Mantén la notificación del gateway visible.
3. Abre la app periódicamente.
4. En Xiaomi/Huawei/Samsung activa también “inicio automático” si existe.

La app muestra el estado en **Diagnóstico**.

## 9. Panel en la app

- **Resumen**: envíos, entregas y tasas del periodo.
- **Historial**: búsqueda y filtros por estado/dispositivo.
- **Dispositivos**: estado del gateway y uso del día.
- **Uso**: por día, dispositivo, SIM y API Key.
- **Diagnóstico**: permisos, red, WebSocket y copia saneada del reporte.

## 10. Privacidad

- La app **no lee tus SMS personales**; solo envía los mensajes ordenados por
  tu integración y observa sus propios resultados.
- Los números se muestran enmascarados en paneles e historial.
- Nunca compartas API Keys ni contraseñas por chat o correo.
- El reporte de diagnóstico no incluye teléfonos, tokens ni contenido.

## 11. Límites y expiración

- Cada dispositivo puede tener límites diarios/mensuales de segmentos.
- Los mensajes expiran si no se reclaman a tiempo (`expiresInSeconds`).
- Un mensaje en `UNKNOWN` no se reenvía automáticamente: confirma con el
  destinatario antes de reenviar.

## 12. Problemas frecuentes

| Síntoma | Acción |
|---|---|
| No llegan trabajos | Revisar gateway, batería, internet y WebSocket |
| Error 401/403 | Revisar API Key, ambiente y estado del dispositivo |
| SMS no enviado | Verificar SIM, saldo, permiso y límites |
| WhatsApp/otros SMS no | La app no interviene en tus SMS personales |

Más detalle en `docs/production/ANDROID_TROUBLESHOOTING.md`.

## 13. Soporte

Incluye el texto de **Copiar diagnóstico**, versión de la app, modelo del
teléfono y hora del incidente. No incluyas contraseñas ni claves.