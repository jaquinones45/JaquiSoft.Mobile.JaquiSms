# Onboarding (Fase 07)

> **Reemplazado en fase 10.5.** El onboarding informativo pre-login fue eliminado.
> El flujo vigente es post-login, de 3 pasos (permisos, dispositivo, credencial):
> ver [ONBOARDING_FLOW.md](ONBOARDING_FLOW.md). El contenido siguiente se conserva
> como referencia histórica.

`features/onboarding/OnboardingScreen.kt` implementa el flujo guiado de 7 pasos (§11).

## Pasos

1. **Bienvenida** — propósito de la app: gateway SMS administrado desde el teléfono.
2. **Cuenta** — iniciar sesión o registrarse; la sesión es obligatoria para administrar.
3. **Dispositivo** — registrar el teléfono como gateway; se puede posponer.
4. **Permisos** — solicitud real de `SEND_SMS` y `READ_PHONE_STATE` vía
   `ActivityResultContracts.RequestMultiplePermissions`. Si se deniegan, la app explica el
   impacto y no envía nada.
5. **SIM** — selección de la SIM por defecto (Dual SIM incluido).
6. **Límites** — resumen de límites diarios/mensuales y aceptación explícita.
7. **Finalizar** — resumen y botón de cierre que marca `onboardingCompleted`.

## Reglas

- El botón **Siguiente** se deshabilita en el paso de límites hasta aceptar.
- El indicador `StepBar` muestra el progreso (7 segmentos).
- `stepIndex` y la aceptación se guardan con `rememberSaveable` (sobreviven rotación).
- No se solicitan permisos de lectura de SMS personales en ningún paso.
- El onboarding usa datos reales del dispositivo (manufacturer/modelo vía Build) y de la
  sesión; no hay cifras ficticias.