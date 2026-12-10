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
| `reset_app` cierra la pantalla de telemetría del onboarding (0.3.8) antes de esperar Home. | Sin eso el reset quedaba esperando `Rutina de Hoy` y todos los casos fallaban en cascada con un timeout de Home. | `adb_e2e_verify.py --cases` (cualquier caso que arranque con reset) |
| La card de la serie activa mide su contenido: no puede quedar aire muerto entre la última fila (RIR) y el borde inferior. | #26 se resolvió con un Card que llenaba el alto y `spacedBy`: en pantallas altas dejó 130–250 dp de hueco bajo PESO/REPS (reporte 2026-12-09). | `issue_35_card` (E2E) |
| El campo de peso/reps arranca vacío y el plan se muestra como fantasma gris (alpha 0.45); el texto sugerido nunca se precarga como valor real. | En 0.3.8 el plan del calentamiento se pintó como texto sólido, el tecleo se agregaba y no había guía. | `issue_28_5b` + `issue_35_card` (E2E) |
| Completar una serie de CALENTAMIENTO arranca el descanso y postea la notificación del timer, igual que una efectiva. | La guarda de `toggleSetCompleted` filtraba por `isWorkingSet()`: sin timer ni aviso tras aproximaciones. | `issue_35_warmup` (E2E) |
| Apagar "Anotar calentamientos" con la sesión abierta borra los calentamientos pendientes y apaga el modo calentamiento. | El toggle sólo aplicaba al iniciar la próxima sesión; la sesión en curso seguía mostrando y sugiriendo calentamientos. | `issue_35_warmup` (E2E) |
| El fin del descanso avisa con sonido corto por el canal `rest_finished_v1` posteado por una alarma (exacta si el sistema lo permite), y cancela la alarma al saltar/ajustar/terminar. | El aviso dependía de un MediaPlayer en una corrutina del proceso: con pantalla bloqueada no sonaba. | `issue_rest_alarm` (E2E) |
| El hábito "entreno al fallo" se deriva de las últimas 10 series efectivas (≥6, ≥2 sesiones, ≥70% fallo/RIR 0) y precarga RIR 0 sólo en esos ejercicios. | El detector nunca disparaba: el fallo se marcaba sólo con `rir == null` y las series nacían con RIR. | `RirHabitDetectorTest` (7 tests) |
