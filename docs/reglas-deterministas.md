# Reglas deterministas

Reglas que ya rompieron el repo una vez. Cada una tiene un chequeo automático que falla si vuelve a pasar. Si tocás el área, corré el chequeo antes de commitear.

| Regla | Por qué | Chequeo |
|---|---|---|
| `SCHEMA_VERSION` y `@Database(version=...)` salen de la misma constante (`GYM_DB_VERSION`). | Estuvieron desalineados (9 vs 8): un backup v9 se etiquetaba v8 y un build viejo lo importaba perdiendo datos. | `SchemaVersionGuardTest` |
| Toda columna o tabla nueva lleva migración y test de migración. | Sin migración, Room borra la DB o revienta al abrir. | `MigrationXToYTest` en `app/src/test/java/com/gymapp/data/` |
| El parser de feedback acepta `kind  : bug` y `Kind` + valor en la línea siguiente. | Web3Forms cambió el formato y los mails se ignoraron en silencio con la corrida en verde. | `python tools/feedback/fetch_feedback.py --selftest` |
| El mock del E2E refleja la card única de la sesión activa (2 inputs, chips de RIR, botones reales). | El harness viejo daba falso verde validando una UI que no existía. | `python tools/e2e/adb_e2e_verify.py --self-test` |
| Un dropset suma volumen pero cuenta como una sola serie efectiva. | PR, metas, superseries, orden y gráficos se inflaban con cada drop. | Tests de `VolumeCalculator` / métricas de sesión |
| El orden de ejercicios de una sesión se lee de la columna persistida, no se recalcula desde `completedAt`. | El drag se revertía al recomponer el orden. | `SessionComparisonTest`, migración 9→10 |
| Los casos E2E resetean la app (`pm clear` + onboarding) antes de correr. | El estado de un caso contaminaba al siguiente y daba fallos falsos. | `adb_e2e_verify.py --flow workout --cases` |
