# Design System (Fase 07)

Sistema de diseño centralizado en Material 3 para toda la aplicación JaquiSMS.

## Ubicación

- `core/designsystem/Theme.kt` — colores, tipografía, formas y `JaquiSmsTheme`.
- `core/designsystem/ThemeMode.kt` — `ThemeMode` (SYSTEM / LIGHT / DARK) y `AppLanguage`.
- `core/designsystem/Components.kt` — componentes base.
- `core/designsystem/ComponentsExtra.kt` — componentes complementarios.
- `core/designsystem/UiState.kt` — estados de UI reutilizables.

## Tokens de color (§6)

| Token | Claro | Oscuro |
|---|---|---|
| Primary | `#635BFF` | `#818CF8` |
| Background | `#F8FAFC` | `#0F172A` |
| Surface | `#FFFFFF` | `#1E293B` |
| Surface secondary | `#F1F5F9` | `#334155` |
| Text primary | `#0F172A` | `#F8FAFC` |
| Text secondary | `#64748B` | `#94A3B8` |
| Border | `#E2E8F0` | `#475569` |
| Success | `#16A34A` | `#4ADE80` |
| Warning | `#D97706` | `#FBBF24` |
| Error | `#DC2626` | `#F87171` |

## Espaciado

`Spacing.xs = 4dp`, `sm = 8dp`, `md = 12dp`, `lg = 16dp`, `xl = 24dp`, `xxl = 32dp`.

## Tipografía

Escala Material 3 (`displaySmall` … `labelSmall`) con soporte completo de escalado del sistema.

## Tono de estado

`StatusTone` (SUCCESS / WARNING / ERROR / NEUTRAL) se traduce en `StatusChip`, `StatusRow`
e `InfoRow` para mantener semántica de color coherente en todas las pantallas.

## Componentes base

- `ScreenTitle(title, subtitle?)`
- `SectionCard(title?)`
- `DetailScaffold(title, onBack, actions?)`
- `InfoRow(label, value)`
- `StatusRow(label, value, tone)`
- `StatusChip(text, tone)`
- `EmptyState(icon, title, body)`
- `LoadingState()`
- `InlineError(text, retryLabel, onRetry)`
- `PendingNotice(text)`
- `PrimaryActionButton(text, onClick, enabled)`

## Reglas

1. Ninguna pantalla define colores propios: siempre `MaterialTheme.colorScheme`.
2. Los estados vacíos usan `EmptyState`; los errores recuperables usan `InlineError`.
3. Las acciones destructivas usan `AlertDialog` con confirmación explícita.
4. El modo oscuro y el idioma (es/en) se aplican globalmente desde ajustes.