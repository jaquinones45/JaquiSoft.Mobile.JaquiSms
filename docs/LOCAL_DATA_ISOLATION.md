# Aislamiento de datos locales — Android

Fase 03 añade identidad de usuario/cuenta sin mezclar datos: cada mensaje del historial
pertenece a un **scope**, y la app solo muestra el scope activo.

## Scopes

| Scope | Significado | Filas |
| --- | --- | --- |
| `LOCAL` | dispositivo sin sesión iniciada (datos previos a fase 03, `ownerScope IS NULL`, y envíos hechos sin sesión) | visibles solo sin sesión |
| `USR:<userId>` | usuario autenticado que aún no eligió cuenta | ninguno en fase 03 (no se envían SMS sin cuenta) |
| `ACC:<accountId>` | cuenta activa | todo envío hecho con esa cuenta |

`LocalScopeProvider` / `SessionManager.scope` cambian de valor al iniciar sesión, elegir
cuenta o cerrar sesión; `SmsRepository` observa ese `StateFlow`.

## Consultas

`sms_messages` gana la columna `ownerScope TEXT NULL` (índice `index_sms_messages_ownerScope`).

```sql
SELECT * FROM sms_messages
WHERE ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)
ORDER BY createdAt DESC
```

Consecuencias probadas (`SmsRepositoryTest`):

- Sin sesión se ven las filas legacy/null; al entrar a una cuenta, **no** se reasignan ni
  se ocultan para siempre: siguen siendo locales del dispositivo.
- Dos cuentas en el mismo teléfono ven historiales distintos; un `USR:` sin cuenta no ve
  filas de cuentas.
- Borrar historial (`clearHistory`) elimina solo las filas terminadas del scope activo visibles
  por la consulta.

## Migración 2 → 3

`MIGRATION_2_3` (Room versión 3):

1. `ALTER TABLE sms_messages ADD COLUMN ownerScope TEXT` (null para las filas existentes).
2. `CREATE INDEX index_sms_messages_ownerScope`.

No se copia, borra ni asigna ninguna fila histórica. La migración se prueba en
`Migration2To3Test` con una base v2 construida a mano (fila legacy `legacy-1`, ajustes),
verificando que el mensaje sobrevive, su `ownerScope` queda `NULL`, el scope `LOCAL` lo ve,
el scope `ACC:` no, el índice existe y los ajustes se conservan.

## Trabajo pendiente al cambiar de contexto

- `SmsProcessor` y los workers operan sobre `sms_processing_jobs`; al cambiar de cuenta o
  cerrar sesión **no** se reasignan jobs: los pendientes se pausan (el procesador respeta el
  scope del job creado).
- Los callbacks `SENT/DELIVERED` de `SmsSendReceiver` actualizan la fila por `messageId`
  (no dependen del scope), por lo que un cambio de cuenta a mitad de envío no pierde el estado.
- `HistoryCleanupWorker` borra por antigüedad (14 días), independientemente del scope; nunca
  borra envíos en curso.

## Backup

`android:allowBackup="false"`: el historial y el snapshot cifrado no salen del dispositivo.
El scope no se guarda en preferencias globales; se deriva de la sesión.

## Pruebas

`SmsRepositoryTest` (aislamiento LOCAL/USR/ACC, no reasignación, borrado), `Migration2To3Test`,
`AuthRepositoryTest` (logout vuelve a `LOCAL`) y `SessionManagerTest` (scope por estado).
