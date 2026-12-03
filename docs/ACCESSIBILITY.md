# Accessibility (Fase 07)

## Base

- Material 3 con soporte de escalado de fuente del sistema y modo oscuro.
- Todos los controles usan tamaños mínimos táctiles de Material (48dp).
- Contraste: tokens §6 cumplen AA en texto principal y secundario sobre sus superficies.

## Semántica

- Los `StatusChip` combinan color **y** texto (`Entregado`, `Fallido`, …): el color nunca
  es la única señal.
- Los iconos interactivos tienen `contentDescription`; los decorativos no lo exponen.
- Las listas usan `key` estable (`messageId`, `apiKeyId`) para navegación por accesibilidad.
- Los diálogos destructivos tienen título y cuerpo descriptivos.

## Texto e idioma

- Todos los textos viven en recursos (`values/`, `values-es/`).
- Los ejemplos de código y valores técnicos permanecen en monoespaciado seleccionable.
- Fechas y números se formatean con `TimeFormat` / `NumberFormat` según locale.

## Verificación

- Revisión estática de los composables y `lintDebug` sin errores.
- La validación con TalkBack en dispositivo físico queda ⏳ (sin emulador/dispositivo
  disponible en este entorno).