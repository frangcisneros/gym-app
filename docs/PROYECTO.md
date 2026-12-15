# GymApp — Documento de proyecto

> Estado vivo del proyecto. Actualizar este archivo en cada iteración, el mismo día.
> Última actualización: **2026-12-15**

## 1. Qué es

Tracker de entrenamientos offline-first para Android, inspirado en Hevy. Kotlin + Jetpack Compose + Material 3, Room para persistencia local. Sin backend ni cuentas.

- Repo: `C:\\Users\\Francisco\\Documents\\Github\\gym-app`
- APK debug: `app\build\outputs\apk\prod\debug\app-prod-debug.apk`
- Dispositivo de prueba: Motorola Edge 60 Pro por ADB inalámbrico (`adb devices`)

## 2. Stack y comandos

> Entorno de pruebas (emulador, AEHD, capturas, datos demo): [`docs/EMULADOR.md`](EMULADOR.md).

| Pieza | Versión / nota |
| --- | --- |
| Kotlin | 2.x, JVM 21 |
| Compose BOM | Material 3, Compose UI |
| Room | KSP, DB version **7** |
| Coil | GIFs locales de `assets/exercises` |
| minSdk / targetSdk | 26 / 35 |

```powershell
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug
adb install -r app\build\outputs\apk\prod\debug\app-prod-debug.apk   # principal, actualiza sin borrar datos
```

**Una sola app:** `com.gymapp`. El modo dueño (código en Ajustes) agrega el panel de features y el disparo del agente; no hay flavor de desarrollo.

**Suite principal de UI (JVM):** `app/src/test/java/com/gymapp/ui/e2e/` con Robolectric + Compose UI Test + Room in-memory. Corre sin emulador con `bash tools/release/gate.sh jvm` (~60 s los 12 casos activos; un caso ~11 s). Todo lo que se pueda probar de esa forma se prueba así. La suite `:e2e` (UiAutomator en device) queda como legacy para lo que Robolectric no simula; detalle y comparación en [`UI-JVM-MIGRATION.md`](UI-JVM-MIGRATION.md).

## 3. Arquitectura

MVVM en un solo módulo.

```
app/src/main/java/com/gymapp/
  MainActivity.kt            -> setContent { GymTheme { GymApp(vm) } }
  GymApplication.kt          -> crea la DB
  data/
    Entities.kt              -> entidades Room + enums (DB v7)
    GymDao.kt                -> consultas y transacciones
    GymDatabase.kt           -> versión 7, migraciones 2->7 y seed
    SeedCatalog.kt           -> catálogo (38) + rutinas del usuario + grupos 4/5 días
    BackupRepository.kt / BackupCodec.kt -> export/import JSON versionado
    AppClock.kt              -> reloj lógico (debug day offset)
    GymTypeConverters.kt
  domain/                    -> lógica pura y testeada
    WorkoutMath.kt           -> 1RM, volumen, duración, discos, posición de serie
    VolumeCalculator.kt      -> volumen por músculo
    RoutineOrderer.kt        -> presets de orden y entidades desde el builder
    AdaptiveScheduler.kt     -> agenda semanal adaptativa
    AlternativeExerciseEngine.kt
    GoalEvaluator.kt
    PrDetector.kt
    SessionComparison.kt     -> comparación contra sesión anterior
    ProgressionEngine.kt     -> doble progresión (3 estados)
    WarmupPlanner.kt         -> rampa de calentamiento por %
    OrderMemory.kt           -> orden real vs rutina
    MissedDayPlanner.kt      -> planes A/B/C de recuperación
    SubstitutionMemory.kt    -> sustitutos repetidos -> permanente
    PatternCoverage.kt       -> cobertura/redundancia por slot
    WeeklyVolumeAdvisor.kt   -> volumen semanal y descarga
    ShortSessionPlanner.kt   -> sesión corta
    VolumeFunFacts.kt        -> equivalencias con emoji (elefante, lancha, ...)
  ui/
    GymApp.kt                -> navegación + resumen + diálogos (orden, entreno libre)
    GymViewModel.kt          -> estado único (GymUiState) y acciones
    WorkoutScreen.kt         -> sesión activa (card, descanso, series, carrusel)
    MainPanelScreen.kt       -> home / onboarding
    HistoryScreen.kt         -> historial, récords y gráficos
    ExercisesScreen.kt       -> catálogo
    ExerciseGif.kt           -> miniatura + detalle de ejercicio
    ProgressChart.kt         -> gráfico reutilizable por ejercicio
    RoutinesScreen.kt        -> gestión de rutinas (editar/vaciar/borrar)
    RoutineBuilderScreen.kt  -> crear/editar con orden manual o preset
    RoutineGroupsScreen.kt   -> grupos, agenda y variantes 3/4/5 días
    Celebration.kt           -> emoji bailando + fuegos artificiales
    RestTimerNotifications.kt-> notificación de descanso con acciones
    GoalsAndSettingsScreens.kt
    Theme.kt                 -> GymColors
```

### Flujo de estado

`GymDao` expone `Flow`s -> `GymViewModel` combina `coreFlow` + `domainFlow` + `transientFlow` -> `GymUiState` -> pantallas Compose. No hay estado de sesión fuera de Room: la sesión activa es un `workout` con `finishedAt = NULL` y sus `workout_sets`.

## 4. Modelo de datos (Room v12)

| Tabla | Rol |
| --- | --- |
| `exercises` | catálogo (ES/EN, músculos, GIF, alternativas, `slot` desde v6; **v7**: `plane`, `length`, `unilateral`, `resistanceProfile`, `technicalLevel`, `contraindications`) |
| `routines` / `routine_exercises` | rutina y su orden (`sortOrder`), series objetivo, descanso, RIR objetivo, `warmupSets`; **v7**: `routines.orderSuggestionDismissedAt` |
| `workouts` | sesión; activa si `finishedAt IS NULL` |
| `workout_sets` | serie: peso, reps, tipo (trabajo/calentamiento/aproximación), fallo, RIR, RM manual, `replacedFromExerciseId`, **`completedAt`** |
| `exercise_prescriptions` | **v6**: target de la próxima sesión por ejercicio; **v7**: `stagnantSessions` para el deload |
| `exercise_substitutions` | **v7**: sustituciones registradas (de → a, fecha, series completadas) para "hacer por defecto" |
| `user_preferences` | idioma, onboarding, días de gimnasio, grupo activo, offset de debug, `autoAdvanceOnComplete`, `rememberWarmupSets`, **v6**: progresión y equipamiento; **v7**: `celebrationsEnabled`, `deloadPending`, `missedPromptDismissedEpochDay` |
| `routine_groups` / `routine_group_slots` | split semanal por día |
| `day_overrides` | descanso manual, gimnasio cerrado, rutina forzada |
| `session_notes` | notas etiquetadas por día/sesión |
| `goals` | objetivos por ejercicio o rutina |

Migraciones: `2->3` (enriquecimiento), `3->4` (`completedAt`), `4->5` (`warmupSets` + dos toggles) `5->6` (slot, prefs de progresión/equipo, `exercise_prescriptions`) y `6->7` (metadatos finos del catálogo, `exercise_substitutions`, cierre de sugerencia de orden, `stagnantSessions`, prefs de festejos/descarga/prompt salteadas).
Nunca editar una migración publicada: agregar una nueva y subir `version`.

## 5. Funcionalidades actuales

- **Home**: rutina sugerida según agenda, grupos semanales, estado (al día / recuperable / descanso), inicio de rutina o entreno libre.
- **Una sola app:** `com.gymapp`. El modo dueño (código en Ajustes) agrega el panel de features y el disparo del agente; no hay flavor de desarrollo.
- **Sesión activa**: card enfocada con **una serie por vez**, título + GIF + swap/calculadora. Pills: `Serie anterior`, `Serie X de Y` (calentamiento: `Calent. X de Y`, numeración aparte), `Calent.` (modo calentamiento continuo) y el check **OK**, que es **el único botón para avanzar** (no existe "serie siguiente"). Abajo: PESO/REPS grandes con la sesión anterior en gris (placeholder) y RIR con chips; fila `Fallo`, `RM auto/manual`, `+ Serie` y `Quitar`; banner **Saltar calentamiento** cuando corresponde y **Sugerencia** con `Usar`. Al completar una serie de trabajo la card pasa a **modo descanso**: sólo timer grande, `-15 s`, `+15 s` y `Saltar descanso`; al saltarlo/terminar avanza a la serie siguiente. El carrusel de ejercicios queda fijo abajo, junto a la barra de navegación.
- **Rutinas reales sembradas**: Push (lunes), Pull (martes), Piernas (jueves) y Full Body (viernes), más Push B/Pull B para la variante de 5 días; grupos **Semana 4 días** (activo) y **Semana 5 días**; gimnasio abierto lun–vie. Catálogo de **38 ejercicios** (se sumaron Pec Deck, Press en Máquina, Lateral en Polea, Tríceps sobre la Cabeza con Soga, Curl en Polea y Aductor en Máquina).
- **Entreno libre → rutina**: al terminar una sesión libre, después del resumen ofrece **¿Guardar como rutina?** con nombre editable; guarda los ejercicios en el orden en que se hicieron, con sus series efectivas y calentamientos. Si el entreno libre está vacío, hay un botón **Agregar ejercicio** visible.
- **Orden de sesión (nuevo)**: carrusel de pasados/actual/siguientes con el **tiempo del ejercicio actual** y una card "+" para agregar ejercicio; el orden real se guarda con `completedAt`.
- **Fin de sesión (nuevo)**: resumen con volumen, series y equivalencia divertida ("levantaste el equivalente a ...").
- **Sobrecarga progresiva asistida (v6)**: doble progresión por ejercicio; la sesión siguiente precarga lo hecho y muestra "Sugerencia: 62,5 kg × 8 · RIR 2" con `Usar`.
- **Calentamiento automático por % (v6)**: rampa 45/70/85 % (compuestos) o 55 % (aislados) al iniciar la sesión, redondeada al escalón del equipo, si no hay calentamientos recordados.
- **Backup (v6)**: exportar/importar toda la base en JSON versionado desde Ajustes, con confirmación destructiva.
- **Rutinas editables (v7.1)**: pantalla `Rutinas` (Home → Rutinas) con Iniciar, Editar, Sesión corta, Vaciar ejercicios y Borrar; el builder en modo edición precarga nombre y ejercicios y guarda con el mismo id, así que el historial y las comparaciones se mantienen. Borrar/vaciar no toca sesiones pasadas (cada una guarda nombre y series).
- **Semanas de 3/4/5 días**: en Rutinas y Agenda, cada grupo tiene "Semana corta (feriado): 3/4/5 días", que crea una variante del mismo split sobre los primeros días abiertos; en Home se cambia el grupo activo con chips.
- **Flujo de series claro (v7.1)**: la pill siguiente ya no agrega series (se oculta en la última); se agrega con `+ Serie` explícito o con `Serie extra` al terminar el ejercicio. Al completar todas las series la card se pinta verde con "Ejercicio terminado", `Siguiente ejercicio` y `Serie extra`.
- **Modo calentamiento**: el pill `Calent.` es un modo; mientras está prendido, las series que se hacen se cargan como calentamiento (y se agregan automáticamente al seguir); al apagarlo vuelven a ser efectivas.
- **Saltear calentamiento**: cuando hay calentamientos pendientes y series efectivas por hacer, aparece un banner "🔥 Calentamientos pendientes — Saltear" que borra los calentamientos no hechos y enfoca la primera serie efectiva.
- **Carga guiada**: peso/reps de la sesión anterior se muestran en gris como guía (no son texto real; hay que escribir o tocar `Usar`), y el RIR arranca con el valor que el usuario suele declarar (fallback 1), sin tener que marcarlo en cada serie.
- **RM doble**: el pill muestra `RM auto <calculado>` siempre y, si hay RM manual, `RM <manual> · auto <calculado>`.
- **Festejo con dibujos**: el resumen muestra el emoji del equivalente (elefante, lancha, heladera, auto...) bailando con fuegos artificiales; se puede apagar con "Festejos y animaciones".
- **Día perdido (v7)**: si quedó una sesión pendiente, Home pregunta "no fui / me olvidé / ya lo hice"; si no fuiste ofrece 3 planes de recuperación (frecuencia 2, full body corto o frecuencia 1 con más volumen) con recomendación y costo.
- **Memoria del orden (v7)**: si la última sesión tuvo un orden distinto, al cerrar el resumen propone guardarlo en la rutina (con silencio de 4 semanas).
- **Sustitutos por defecto (v7)**: el diálogo de alternativa recuerda cuántas veces usaste ese reemplazo y permite hacerlo permanente en la rutina.
- **Cobertura de rutina (v7)**: el builder avisa redundancia por patrón/ángulo y sugiere el slot faltante (sólo cuando hay redundancia real).
- **Récords y festejos (v7)**: panel de PRs en Historial con equivalencias divertidas; toggle "Festejos y animaciones".
- **Volumen semanal y descarga (v7)**: tarjeta con series directas/sinergistas por músculo (últimos 7 días) y sugerencia de semana de descarga con 2+ criterios.
- **Sesión corta (v7)**: botón "Corta" en la lista de rutinas (3-4 compuestos, 2 series, ~30 min).
- **Notificación de descanso (v7)**: cronómetro con acciones −15/+15/Saltar (permiso POST_NOTIFICATIONS pedido al primer descanso).
- **Historial**: sesiones expandibles, volumen por músculo, PRs, gráficos por ejercicio con selección múltiple.
- **Ejercicios**: búsqueda ES/EN, filtro por músculo, GIF, detalle con gráfico de progreso, alta de ejercicios propios.
- **Rutinas**: creación guiada por músculo y preset de orden, creación/borrado, gráficos de los ejercicios de una rutina.
- **Rutinas y Agenda**: una sola sección con split semanal, rutinas de cada grupo, días de apertura y overrides.
- **Objetivos y notas**: objetivos por ejercicio/rutina y notas de sesión.
- **Ajustes**: idioma, toggles de entrenamiento (auto-avance, memoria de calentamientos, sugerencias de progresión, calentamiento por %, festejos), equipamiento (peso de barra y escalones), backup (exportar/importar), días del gym.

## 6. Reglas de dominio importantes

- **Volumen** = `peso * reps` de series de trabajo completadas (`VolumeCalculator` / `WorkoutMath.totalVolumeKg`).
- **1RM Epley** = `peso * (1 + reps/30)`; si hay RM manual, manda el manual.
- **PREV** = última sesión finalizada que contenga ese ejercicio (no la última de la rutina).
- **Comparación de sesión** = contra la última sesión finalizada de la misma rutina; detecta ausente, distinto orden y sustitución.
- **Orden real** de ejercicios = los completados primero, ordenados por `completedAt` mínimo; el resto, por orden de creación de sus series (que sigue el `sortOrder` de la rutina).
- **Descanso** = `routine_exercises.restSeconds` si existe; si no, 90 s. Se inicia al completar series **de trabajo y de calentamiento**; los drops no arrancan un descanso nuevo. Mientras corre, la card entra en **modo descanso** (sólo timer, ±15 s y Saltar) y al saltarlo o terminar el timer avanza a la siguiente serie pendiente. El aviso de fin usa una alarma exacta (con fallback si el sistema no la permite) y el canal de notificación `rest_finished_v1`.
- **Calentamiento** = grupo aparte: no cuenta para el total de series efectivas configurado en la rutina, pero completar una serie de calentamiento sí arranca el descanso y el aviso del timer (ver 18).
- **Series planificadas al iniciar** = `max(defaultSets, series efectivas de la última sesión con ese ejercicio)` para las efectivas + `max(warmupSets de la rutina, calentamientos de la última sesión)` para los calentamientos si `rememberWarmupSets` está ON (si está OFF: solo `warmupSets` de la rutina). Las series de calentamiento se prellenan con los valores de la última sesión, matcheando por grupo (calentamiento con calentamiento, efectiva con efectiva).
- **Auto-avance** = al tocar OK la serie se completa y el foco pasa a la siguiente serie no completada (o al siguiente ejercicio). Si es una serie de trabajo con descanso, el avance queda **pendiente hasta que el descanso se salte o termine**; si `autoAdvanceOnComplete` está OFF, no se avanza automáticamente. No hay botón manual de "serie siguiente": el avance es con OK y con `Saltar descanso`.
- **RIR** = chips 0/1/2/3/4+/— (1 toque); `—` = sin dato. 0 equivale a fallo (`WorkoutMath.withRir` mantiene `reachedFailure` sincronizado).
- **Progresión (v6)** = `domain/ProgressionEngine.kt` (puro): objetivo cumplido -> +1 rep; tope del rango -> +escalón y vuelve al piso; no cumplió -> mantiene; fallo de piso 2 sesiones seguidas -> −5 %; incremento > 10 % de la carga -> puente de +1 rep; chip "4+" en todas + objetivo cumplido -> +escalón. El RIR declarado sólo restringe si supera `rirTarget + 1`. `exercise_prescriptions` guarda el target vigente y `failedFloorLastSession`.
- **Calentamiento automático (v6)** = `domain/WarmupPlanner.kt`: compuestos 45 % x8 / 70 % x5 / 85 % x3; aislados 55 % x8; redondeo al escalón, piso = barra vacía (o escalón), dedupe por peso, máximo 3 y sólo para el primer ejercicio de cada `slot`. Se genera al iniciar la rutina y sólo si no hay calentamientos recordados.
- **Redondeo de carga** = `ProgressionEngine.roundWeight`: barra desde el peso de barra en múltiplos del escalón; el resto en múltiplos del escalón; nunca por debajo del mínimo del equipo.
- **Orden sugerido (WP4)** = `OrderMemory`: compara el orden real (por `completedAt`) de la última sesión con el `sortOrder`; si cambió, sugiere guardarlo al cerrar el resumen; descartarlo silencia 28 días (`routines.orderSuggestionDismissedAt`).
- **Día perdido (WP3)** = `MissedDayPlanner` con los `missedSlots` del scheduler: A) recuperación con 2 compuestos por rutina (máx 4, 2 series) si hay ≥2 días y ≥60 min; B) full body corto (3 compuestos, 2 series) si hay ≥1 día; C) frecuencia 1: +1/+2 series por músculo en las próximas sesiones. La decisión marca los días con `DayOverride(SKIPPED_MISSED)` o crea la sesión retroactiva ("ya lo hice") y no vuelve a preguntar ese día (`missedPromptDismissedEpochDay`).
- **Sustituciones (WP5)** = `SubstitutionMemory`: 3 cambios iguales en 90 días habilitan "hacer por defecto"; aplicarlo reemplaza el ejercicio en la rutina (`replaceRoutineExercise`) conservando el historial de sesiones.
- **Cobertura (WP6)** = `PatternCoverage`: bucket `slot|plane|length|unilateral`; ≥3 en el mismo bucket = redundancia; el slot faltante sólo se sugiere si ya hay redundancia (nunca como "rutina incompleta").
- **Volumen semanal (WP8)** = `WeeklyVolumeAdvisor` sobre los últimos 7 días lógicos: bandas sobre series **directas** (LOW <6, OK 6-20, HIGH >20) y aviso aparte si el conteo fraccional supera 24; descarga sistémica sólo con 2+ criterios (fallos de piso, sesiones estancadas, reps cayendo + RIR ≤1, dolor). Aplicarla pone `deloadPending` y la próxima rutina usa la mitad de las series (misma carga).
- **Sesión corta (WP12)** = `ShortSessionPlanner`: compuestos primero sin repetir slot, 3-5 ejercicios, 2 series si <30 min; `lostWorkingSets` estima lo que se pierde.
- **Descanso en notificación (WP10)**: notificación con cronómetro y acciones que hablan con el ViewModel por `RestTimerBridge`; el estado real sigue en el ViewModel (si el proceso muere, las acciones no hacen nada).
- **Edición de rutinas**: `updateRoutine` conserva el `routineId` (historial y comparación por rutina siguen); `clearRoutine` deja la rutina sin ejercicios; `deleteRoutine` no toca `workouts`/`workout_sets` (cada sesión guarda `title` y sus series) y los slots del grupo quedan sin asignar.
- **Variantes de grupo**: `createGroupVariant` reparte las rutinas del grupo (en orden) sobre los primeros N días abiertos y la deja inactiva con nombre `· Nd`; activarla cambia la agenda de la semana.
- **Modo calentamiento**: transitorio por sesión (`warmupMode`), no se persiste; al completar en modo ON convierte/marca la serie como calentamiento y avanza o agrega otra; al apagarlo la serie actual vuelve a efectiva.
- **RIR por defecto**: `learnedRir()` = valor más frecuente declarado en las últimas series (fallback 1); se precarga en las series nuevas.
- **Placeholders**: las series nuevas se crean con peso/reps 0; la card muestra la sesión anterior en gris (30sp, alfa 0.45) y sólo se guarda lo que el usuario escribe o aplica con `Usar`.
- **Saltar calentamiento**: `skipWarmups(exerciseId)` apaga el modo calentamiento y borra las series de calentamiento **no completadas** de ese ejercicio (no quedan registradas como hechas); el foco pasa a la primera efectiva pendiente.
- **Entreno libre → rutina**: al finalizar una sesión con `routineId == null` se arma `FreeWorkoutSavePrompt` con los ejercicios ordenados por `completedAt`, sus series efectivas (`defaultSets`), calentamientos (`warmupSets`, máx 3) y el RIR de la primera efectiva; se guarda con `createGuidedRoutine` y nombre editable.
- **Datos:** una sola app; arranca con el catálogo, las 6 rutinas y los grupos, sin historial.

## 7. Iteración 2026-11-28 (este cambio)

### Pedido
1. Ejercicio en foco en card grande; carrusel debajo con anteriores y siguientes, actual al centro.
2. Timer a la izquierda de la card enfocada; inputs de peso/reps actuales y anteriores a la derecha; número de serie visible.
3. "Anteriores" = última vez que se hizo el ejercicio **y** serie anterior de la misma sesión.
4. Auto-orden al completar ejercicios fuera de orden; guardar el orden real al finalizar.
5. Avisos por ejercicio: "distinto orden", "no estaba en la sesión anterior", "sustituido por ...".
6. Resumen final con volumen y equivalencia divertida.
7. Gráficos visibles por ejercicio, seleccionables, también desde rutinas y lista de ejercicios.
8. Documentar todo.

### Diseño aplicado
- `WorkoutSetEntity.completedAt`: fuente de verdad del orden real (sobrevive reinicios).
- `SessionComparison`: función pura que devuelve por ejercicio posición previa, orden distinto y sustituciones. Testeada.
- `VolumeFunFacts`: equivalencias (elefante, auto, vaca, heladera, persona, bolsa de cemento...). Testeada.
- `ProgressChart.kt`: un solo composable de gráfico (trazo en `dp`, grilla, puntos) reusado en Historial, Detalle de ejercicio y Rutinas, con selección múltiple.
- La card de sesión muestra una sola serie con navegación x-1/x+1; al llegar al final, x+1 agrega una serie. **Todo el cuerpo son pills** con 6 dp de separación: SERIE y DESCANSO a ancho completo; PESO y REPS a media caja (68 dp de alto, 28 sp); x-1/x+1 a media caja; Fallo/RIR/RM/Borrar en cuatro pills iguales.
- El carrusel usa `ScrollState` + `BoxWithConstraints` para centrar la card actual (no `LazyRow`, pocos ítems) y muestra el tiempo transcurrido del ejercicio actual.
- Timer de descanso usa `restSeconds` de la rutina (antes estaba fijo en 90 s).

### Archivos tocados
- `data/Entities.kt`, `data/GymDatabase.kt` (v4 + migración), `ui/GymViewModel.kt`, `ui/WorkoutScreen.kt`
- `domain/SessionComparison.kt` (nuevo), `domain/VolumeFunFacts.kt` (nuevo)
- `ui/ProgressChart.kt` (nuevo), `ui/HistoryScreen.kt`, `ui/ExercisesScreen.kt`, `ui/ExerciseGif.kt`, `ui/MainPanelScreen.kt` (si aplica)
- `ui/GymApp.kt` (resumen con equivalencia)
- Tests: `SessionComparisonTest`, `VolumeFunFactsTest`, `Migration3To4Test`

### Criterios de aceptación
- Completar todo un ejercicio lo mueve al grupo de "hechos" y enfoca el siguiente pendiente.
- Al reabrir la app en plena sesión, el orden de completados se mantiene.
- La card grande muestra: timer (izq), serie actual sobre total, peso/reps actuales, "Ant" de la última sesión y "Serie" anterior de esta sesión.
- Los avisos aparecen solo cuando hay una sesión anterior de la misma rutina.
- Historial permite elegir varios ejercicios y muestra un gráfico por cada uno.
- El resumen final dice el volumen y la equivalencia.

## 8. Backlog / roadmap

El backlog priorizado, con justificación científica, criterios de aceptación y **prompts listos para implementar**, vive en [`docs/ROADMAP.md`](ROADMAP.md) (12 paquetes WP1-WP12). Resumen:

- **P1**: sobrecarga progresiva asistida (WP1), calentamiento automático por % (WP2), flujo de día perdido (WP3), memoria del orden real (WP4).
- **P2**: sustitutos por defecto (WP5), cobertura de patrones/ángulos con fuente (WP6), récords con festejo configurable (WP7), volumen semanal + deload (WP8), export/import JSON (WP9), catálogo enriquecido (WP11).
- **P3**: timer en notificación (WP10), modo sesión corta (WP12).
- **No construir**: fallo obligatorio, MEV/MAV/MRV como métricas, %1RM fijo, RIR decimales, readiness/HRV, deload por calendario, periodización automática, feed social (ver ROADMAP §5).

Ideas sueltas todavía sin paquete: superseries, rest-pause, ejercicios a peso corporal en volumen/gráficos, notas por serie/ejercicio, importar historial de Hevy (CSV), unidades lb, mediciones corporales y fotos, sincronización opcional.

## 9. Entorno de pruebas

### Emulador (liviano, para agentes)

> Instalación paso a paso, configuración del AVD y troubleshooting: [`docs/EMULADOR.md`](EMULADOR.md).

Se usa el **Android CLI** oficial (`cmdline-tools/latest/bin/android.exe`), con comandos pensados para agentes: `emulator`, `run`, `install`, `input`, `layout`, `screen`.

AVD activo desde 2026-11-28 (segunda tanda): **`medium_phone`** — imagen `system-images;android-35;default;x86_64`, 1080×2400. Renderiza y permite `screen capture`; el árbol de UI se lee con `android layout --flat`. Pasos exactos y troubleshooting en [`docs/EMULADOR.md`](EMULADOR.md) §11 (el AVD `gym_default` de la API 33 ya no existe en esta máquina).

```powershell
# arrancar desprendido (no bloquea el shell; log a archivo)
Start-Process "$env:ANDROID_HOME\emulator\emulator.exe" `
  -ArgumentList '@gym_default','-qt-hide-window','-no-audio','-no-boot-anim','-no-snapshot-load','-gpu','swiftshader' `
  -RedirectStandardOutput "$env:TEMP\emu.log" -RedirectStandardError "$env:TEMP\emu.err"
adb wait-for-device
adb shell getprop sys.boot_completed   # 1 = listo

adb -s emulator-5554 emu kill          # apagar
```

Requisito en Windows: aceleración por hardware. Se instaló el **Android Emulator Hypervisor Driver (AEHD 2.2)** como administrador:

```powershell
android sdk install "extras;google;Android_Emulator_Hypervisor_Driver"
# ejecutar silent_install.bat con UAC aceptado
emulator -accel-check   # debe decir: AEHD is installed and usable
```

**Hallazgo importante:** el AVD `gym_atd` (imagen AOSP **ATD**) arranca y sirve para automatizar por árbol de UI, pero **no renderiza píxeles**: `screencap` devuelve una imagen negra aunque `uiautomator` vea la pantalla. Google documenta que ATD desactiva el render por hardware y que los tests de screenshot no están soportados ahí. Por eso las pruebas visuales se hacen con `gym_default`; `gym_atd` queda como alternativa para tests sólo de estructura.

**Nota de tooling:** no dejar comandos de `tools.shell` en segundo plano mientras se necesiten otros; el harness puede rechazar nuevos procesos. Para el emulador usar `Start-Process` desprendido con logs redirigidos.

### Datos dummy

`tools/dev/seed_demo_data.py` carga 6 semanas de Push/Pull/Leg + Pecho+Tríceps con:
- progresión de pesos (para gráficos),
- una sesión con orden distinto,
- una sesión con ejercicio sustituido (`replacedFromExerciseId`),
- última sesión de pecho sin tríceps (para el aviso "no estaba en la sesión anterior").

```powershell
adb -s <serial> shell am force-stop com.gymapp
adb -s <serial> exec-out run-as com.gymapp cat databases/gymapp.db > gymapp.db
python tools/dev/seed_demo_data.py gymapp.db 4   # 4 = forzar "Pecho + Tríceps" hoy
adb -s <serial> push gymapp.db /data/local/tmp/gymapp.db
adb -s <serial> shell run-as com.gymapp cp /data/local/tmp/gymapp.db databases/gymapp.db
adb -s <serial> shell run-as com.gymapp rm -f databases/gymapp.db-wal databases/gymapp.db-shm
```

### Prueba manual

1. `assembleDebug`, instalar, abrir.
2. Iniciar una rutina con 3+ ejercicios.
3. Completar el tercer ejercicio antes que el primero: debe subir al frente del carrusel y enfocar el siguiente pendiente.
4. Finalizar y abrir Historial: el orden expandido debe coincidir con el orden de completado.
5. Repetir la rutina otro día (o con el offset de debug): ver avisos de orden/sustitución.
6. Ver gráficos en Historial (multi-selección), en el detalle de un ejercicio y desde una rutina.

### Resultado de la corrida 2026-11-28

Verificado en el emulador `gym_default` (visual + ADB) y en Motorola Edge 60 Pro:

- [x] Card enfocada con una serie por vez: timer/descanso y x-1 a la izquierda, PESO/REPS grandes con anteriores al centro, x+1 a la derecha; targets de 46-62 dp.
- [x] x+1 en la última serie agrega una serie; el check completa y avanza; x-1 vuelve.
- [x] Carrusel con tiempo del ejercicio actual y card "+" para agregar ejercicio.
- [x] Cuerpo completo en pills: SERIE, DESCANSO, PESO, REPS, x-1/x+1 y acciones, todas rellenando el ancho con 6 dp entre sí.
- [x] "Ant." (última sesión que hizo el ejercicio) y "Serie ant." (serie anterior de esta sesión).
- [x] Carrusel con hechos/actual/siguientes y **card actual centrada** (probado con 2 y 5 ejercicios, incluida la última).
- [x] Al completar un ejercicio fuera de orden pasa al grupo de hechos y el foco avanza solo.
- [x] Aviso "No estaba en la sesión anterior" (ejercicio nuevo en la rutina).
- [x] Aviso "Distinto orden (antes #1)" (se completó otro ejercicio antes).
- [x] Sustitución: "Reemplaza a Press de Banca (Barra)", con pesos/reps precargados del historial de la alternativa.
- [x] Timer de descanso en el riel con anillo, -15/+15/Saltar; usa `restSeconds` de la rutina.
- [x] Resumen final con volumen y "Levantaste el equivalente a 2.6 vacas".
- [x] Historial con multi-selección de ejercicios y un gráfico por cada uno (trazo, puntos y grilla visibles).
- [x] Gráfico en el detalle de un ejercicio (lista de ejercicios) y en el diálogo de gráficos de una rutina.
- [x] Orden real persistido: el detalle de la sesión lista primero el ejercicio completado con `completedAt`.
- [x] Migración 3→4 sobre la base existente del teléfono (abrió sin crash y conservó datos).
- [x] Generador de datos dummy probado (24 sesiones, 299 series).

### Pendientes/observaciones detectadas

- Los formatos de fecha del Historial usan el locale del sistema; en un emulador en inglés aparecen "Thu, Nov 26" aunque la app esté en español.
- "Agregar Ejercicio" a una sesión libre crea 1 sola serie; el resto se agrega con "+ Agregar Serie" (comportamiento previo, no pedido).
- El AVD ATD no sirve para capturas; documentado arriba.

## 10. Registro de cambios

| Fecha | Cambio |
| --- | --- |
| 2026-11-28 | Documento creado. Rediseño de sesión activa, orden real, comparación con sesión anterior, equivalencia de volumen y gráficos reutilizables. |
| 2026-11-28 (2) | Pills `Serie X de Y` con navegación por nombre, calentamientos como grupo aparte con memoria semana a semana, auto-avance configurable, RIR con flechas desde 10, steppers de series/calentamiento en el builder, DB v5 y migración 4→5. Roadmap con investigación de apps y papers (docs/ROADMAP.md). |
| 2026-11-28 (3) | Revisión de especificaciones: corregidas R2/R3/R4 de sobrecarga (3 estados, RIR vs objetivo, deload 2+ criterios, guarda de Epley), R1/R2/R3/R5/R6/R7 de programación (unilateral, faltantes sólo con redundancia, tope de la opción C, piso de equipo, deload) y roadmap reordenado (WP9 primero, WP11a/WP11b, RIR con chips, equipo/escalones, versiones de migración sin hardcodear). |
| 2026-11-28 (4) | Iteración A: backup JSON (WP9), catálogo con slot/equipo (WP11a), sobrecarga progresiva con RIR chips y equipamiento (WP1), calentamiento automático por % (WP2); DB v6 + migración 5→6; E2E en emulador incluyendo export/import real y migración con datos. |
| 2026-11-28 (5) | Iteraciones B/C/D: día perdido (WP3), memoria de orden (WP4), sustitutos por defecto (WP5), cobertura de rutina (WP6), récords y festejos (WP7), volumen semanal y descarga (WP8), notificación de descanso (WP10), catálogo fino (WP11b), sesión corta (WP12); DB v7 + migración 6→7. |
| 2026-11-28 (6) | Gestión de rutinas (ver/editar/vaciar/borrar + builder en edición), semanas de 3/4/5 días con grupo activo, flujo de series claro (sin +Serie accidental, card terminada verde, serie extra explícita), modo calentamiento, placeholders grises, RIR aprendido, RM auto/manual, layout con carrusel abajo y festejo con emoji + fuegos artificiales. |
| 2026-11-29 (7) | Flavors `prod`/`dev` (dos apps instalables), rutinas reales sembradas + grupos 4/5 días, catálogo 38 ejercicios (aductor, pec deck, etc.), datos demo del flavor dev, descanso a pantalla completa con avance al saltar, sólo OK para avanzar, memoria de orden con una sesión, producción sin debug y guardar entreno libre como rutina. |


## 11. Bitácora de la sesión 2026-11-28

### Entregado

- **Card de sesión rediseñada** según mockup: una serie por vez, `x-1`/`x+1`, check que completa y avanza, y al final `x+1` agrega una serie.
- **Todo el cuerpo en pills**: SERIE + check, DESCANSO a ancho completo, PESO y REPS a media caja (68 dp, 28 sp), navegación a media caja y acciones Fallo/RIR/RM/Borrar en cuatro pills iguales. Separación de 6 dp.
- **Anteriores doble**: "serie ant" (serie anterior de esta sesión) y "sesión ant" (misma serie de la última sesión que hizo el ejercicio).
- **Carrusel**: hechos / actual con tiempo del ejercicio / siguientes / card "+" para agregar ejercicio; la card enfocada queda centrada y conserva los avisos.
- **Orden real**: columna `completedAt` en `workout_sets` (DB v4) y orden por primer completado; el detalle del Historial respeta ese orden.
- **Comparación con la sesión anterior** (`SessionComparison`): "No estaba en la sesión anterior", "Distinto orden (antes #N)", "Reemplaza a…", "La última vez se hizo…".
- **Sustitución** con pesos/reps precargados del historial de la alternativa.
- **Descanso** con `routine_exercises.restSeconds` (antes 90 s fijos).
- **Resumen final** con volumen y equivalencia ("Levantaste el equivalente a …").
- **Gráficos** reutilizables con multi-selección en Historial, detalle de ejercicio y diálogo por rutina.
- **Emulador de agente**: AEHD + AVD `gym_default`, capturas y automatización; documentado en `docs/EMULADOR.md`.
- **Datos demo** reproducibles: `tools/dev/seed_demo_data.py`.

### Verificación

- `./gradlew testDebugUnitTest assembleDebug`: **68 tests OK**.
- Probado en emulador `gym_default` y en Motorola Edge 60 Pro.
- Migración **3→4** sobre la base existente del teléfono (abrió sin crash y conservó datos).
- Recorridos manuales: orden alterado, aviso de orden, aviso de ausencia, sustitución, descanso, resumen, historial multi-gráfico, gráfico en rutina y en detalle.

### Evidencia visual

| Sesión activa | Historial | Detalle de ejercicio |
| --- | --- | --- |
| ![Sesión activa](img/sesion-activa.png) | ![Historial](img/historial-graficos.png) | ![Detalle](img/detalle-ejercicio.png) |

### Archivos nuevos de esta sesión

- `domain/SessionComparison.kt` + test
- `domain/VolumeFunFacts.kt` + test
- `ui/ProgressChart.kt`
- `data/Migration3To4Test.kt`
- `docs/PROYECTO.md`, `docs/EMULADOR.md`, `docs/img/`
- `tools/dev/seed_demo_data.py`

### Archivos modificados

- `data/Entities.kt`, `data/GymDatabase.kt` (v4 + migración)
- `ui/GymViewModel.kt` (orden, comparación, sustitución, descanso)
- `ui/WorkoutScreen.kt` (card de una serie, pills, carrusel, resumen)
- `ui/HistoryScreen.kt`, `ui/ExercisesScreen.kt`, `ui/ExerciseGif.kt`, `ui/GymApp.kt` (gráficos y equivalencia)
- `README.md`, `tools/e2e/E2E_TEST_MATRIX.md`

### Cómo retomar

1. `./gradlew testDebugUnitTest assembleDebug`
2. Arrancar el emulador como indica `docs/EMULADOR.md` §5.
3. Si hace falta data: `tools/dev/seed_demo_data.py`.
4. Instalar en teléfono o emulador y probar el flujo de §9.
5. Actualizar este documento y la bitácora al cerrar la próxima iteración.

## 12. Bitácora de la sesión 2026-11-28 (segunda tanda: calentamientos, RIR y pills)

### Pedido

1. Al completar las reps con OK, completar la serie y pasar a la siguiente automáticamente; default ON y configurable.
2. Pills de navegación con nombre: desde la serie 2, atrás dice "Serie 1" y adelante "Serie 3"; si no hay serie anterior, la pill desaparece.
3. Fusionar "SERIE 2" + "de 3" en una sola pill "Serie 2 de 3" y sumar al lado una pill para marcar/desmarcar calentamiento + el botón OK.
4. Calentamiento como objeto aparte: no cuenta para el total de series efectivas configurado; recordar los calentamientos semana a semana (default ON, configurable y editable en la rutina).
5. Fila Fallo + RIR: pill chica de Fallo y pill de RIR con flechas para sumar/restar, arrancando en 10.
6. Investigación paralela con subagentes (apps consolidadas + papers) y roadmap con prompts para el resto.

### Diseño aplicado

- **DB v5** (migración aditiva `4->5`): `routine_exercises.warmupSets`, `user_preferences.autoAdvanceOnComplete` y `rememberWarmupSets` (ambos default 1).
- **`WorkoutMath.plannedSetCounts`**: las efectivas se calculan con `max(defaultSets, efectivas de la última sesión)` y los calentamientos con `max(warmupSets de la rutina, calentamientos de la última sesión)` si el recuerdo está ON; el prellenado matchea por grupo, no por índice.
- **`WorkoutMath.setPositionLabel`**: numeración separada (Serie X de Y / Calent. X de Y) con variante corta para las pills de navegación.
- **Card**: fila única `[Serie anterior] [Serie X de Y] [Serie siguiente] [Calent.] [OK]`; navegación por nombre y oculta cuando no hay destino; `+ Serie` en la última agrega una serie efectiva. Fila de acciones: `[Fallo] [RIR < n >] [RM] [Borrar]`.
- **Settings**: tarjeta Entrenamiento con los dos switches y explicación de cada uno.
- **Builder**: steppers `Series` (1-10) y `Calent.` (0-6) por ejercicio; el resumen muestra ambos.
- **Accesibilidad**: content descriptions en pills nuevas (`Marcar/Quitar calentamiento`, `Serie anterior/siguiente`, `Bajar/Subir RIR`) para lectores de pantalla y automatización.

### Archivos tocados

- `data/Entities.kt`, `data/GymDatabase.kt` (v5 + migración), `domain/WorkoutMath.kt`, `domain/RoutineOrderer.kt`
- `ui/GymViewModel.kt`, `ui/WorkoutScreen.kt`, `ui/RoutineBuilderScreen.kt`, `ui/GoalsAndSettingsScreens.kt`
- Tests: `WorkoutMathTest` (nuevos casos), `data/Migration4To5Test.kt`
- Docs: `docs/PROYECTO.md`, `docs/EMULADOR.md`, `docs/ROADMAP.md`, `docs/research/*`
- Herramientas: `tools/e2e/check_migration.py` (verifica la migración sobre una DB real)

### Verificación (emulador `medium_phone`, API 35, headless)

- [x] Settings: card Entrenamiento con ambos switches ON por defecto; apagar cada uno tiene efecto inmediato.
- [x] Sesión fresca: `Serie 1 de 3` sin pill de anterior, `Serie 2` y `+ Serie` en los extremos, `Calent.` y OK.
- [x] Ingresar 60 kg x 10 y tocar OK: completa, avanza a `Serie 2 de 3`, aparece `Serie 1`, arranca descanso y el volumen sube a 600 kg.
- [x] Auto-avance OFF: OK completa la serie y el foco se queda en la misma; al reactivarlo vuelve a avanzar.
- [x] Calentamiento separado: al marcar una serie como calentamiento pasa a `Calent. 1 de 1` / `Calent. 2 de 2`, no cuenta en el header (sigue 1 serie efectiva). En esa iteración el OK no iniciaba descanso; desde 0.3.8 el calentamiento sí arranca descanso y aviso (ver §18).
- [x] Memoria de calentamientos: tras terminar una sesión con 2 calentamientos, el mismo ejercicio arranca con `Calent. 1 de 2` y `Calent. 2` (prellenados con los valores de la última sesión) y después `Serie 1 de 3`.
- [x] Recuerdo OFF: la rutina arranca solo con series efectivas (`Serie 1 de 4`, sin calentamientos).
- [x] Configuración manual en el builder: steppers 3 series + 2 calentamientos se guardan y el entreno los respeta aun con el recuerdo OFF.
- [x] RIR: arranca en 10; 10 taps abajo llegan a 0 y activan `Fallo ✓`; subir a 1 desactiva fallo.
- [x] `+ Serie` en la última serie agrega una efectiva (`Serie 4 de 4`) y el foco salta a ella.
- [x] Al completar todas las series del ejercicio el foco pasa al siguiente y el carrusel marca `3/3`.
- [x] Migración **4→5** real: se instaló el APK v4, se completó onboarding + 1 sesión (1 efectiva + 1 calentamiento), se instaló v5 encima y abrió sin crash conservando datos (onboarding, historial, 600 kg, calentamiento y oportunidad de recordar calentamientos).
- [x] Base migrada verificada con `tools/e2e/check_migration.py`: `user_version=5`, columnas nuevas presentes, toggles en 1, rutinas viejas con `warmupSets=0`, series y volumen intactos.
- [x] Regresión visual: Home, Historial/gráficos, detalle de ejercicio con PR y gráfico, Rutinas y Agenda, Objetivos y Notas, Ajustes.
- [x] `./gradlew testDebugUnitTest assembleDebug` OK: **71 tests, 0 fallos** (3 nuevos: numeración de series/calentamientos, cálculo de series planificadas y migración 4→5).

### Evidencia visual

| Sesión (pills nuevas) | Calentamiento separado | Ajustes de entrenamiento |
| --- | --- | --- |
| ![Sesión](img/sesion-activa.png) | ![Calentamiento](img/sesion-calentamiento.png) | ![Ajustes](img/ajustes-entrenamiento.png) |

### Cómo retomar

1. `./gradlew testDebugUnitTest assembleDebug`
2. Arrancar el emulador con los pasos de `docs/EMULADOR.md` §11 (AVD `medium_phone`).
3. Instalar: `adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk`.
4. Si hace falta data: `tools/dev/seed_demo_data.py` o crear una sesión a mano.
5. Próxima iteración: `docs/ROADMAP.md` §7 (Iteración B: WP4 + WP12 + WP3).

---

## 13. Iteración 2026-11-28 (Iteración A: backup, progresión y calentamiento automático)

### Pedido / alcance

Implementar la Iteración A del roadmap revisado: WP9 (backup), WP11a (catálogo mínimo: slot + equipo), WP1 (sobrecarga progresiva con RIR chips y equipamiento) y WP2 (calentamiento automático por %).

### Diseño aplicado

- **DB v6** (migración aditiva `5->6`): `exercises.slot`, `exercise_prescriptions` (target por ejercicio) y 6 columnas nuevas en `user_preferences` (`progressionSuggestionsEnabled`, `autoWarmupPercent`, `barWeightKg`, `incrementBarKg`, `incrementDumbbellKg`, `incrementMachineKg`). `GymDatabase.SCHEMA_VERSION` queda para el backup.
- **`domain/ProgressionEngine.kt`** (puro, 18 tests): tres estados (tope -> +peso y vuelve al piso; objetivo -> +1 rep; no cumplió -> mantiene), fallo de piso a las 2 sesiones -> −5 %, RIR contra `targetRir + 1`, "4+" explícito, puente cuando el escalón > 10 % y redondeo por equipo.
- **`domain/WarmupPlanner.kt`** (puro, 11 tests): rampa 45/70/85 % o 55 %, piso de equipo, dedupe y máximo 3. Se genera al iniciar la rutina si no hay calentamientos recordados y sólo para el primer ejercicio de cada slot.
- **UI**: chips de RIR (0/1/2/3/4+/—) en una fila propia; banner "Sugerencia: X kg × Y · RIR Z" con `Usar` y descarte (sólo en series efectivas); Ajustes con switches de progresión/calentamiento, card de Equipamiento y card de Backup (SAF).
- **Backup**: `data/BackupRepository.kt` recorre las tablas con SQL crudo y `data/BackupCodec.kt` (Kotlin puro, 12 tests) arma/parsea el JSON versionado. Import en una transacción, borrando hijos antes que padres y tolerando columnas nuevas (descarta las desconocidas, rechaza `schemaVersion` futura).

### Verificación (emulador `medium_phone`, API 35, headless)

- [x] **Migración 5→6 real** sobre la base del emulador (v5 con sesiones y calentamientos): abrió sin crash, `user_version=6`, `slot` backfilleado en 32/32 ejercicios, prefs nuevas con defaults y datos intactos.
- [x] Settings: 4 switches, card de Equipamiento (barra 20 / escalones 2,5 / 2 / 5) y Backup.
- [x] Sugerencia inicial: con historial migrado 60×10 mostró "Sugerencia: 60 kg × 10 · RIR 2" (no una regresión al piso del rango).
- [x] Chips de RIR: aplicar `Usar` dejó RIR 2; chips 1 y 3 se guardaron en la DB; volumen y PRs correctos (3×60×11 = 1980 kg).
- [x] Doble progresión: 3×10 -> target 60×11; 3×11 -> 60×12; 3×12 (tope) -> **62,5×6** y el banner de la sesión siguiente lo mostró.
- [x] Calentamiento automático: tras una sesión de sentadilla a 60 kg, la siguiente generó `Calent. 1 de 3` 27,5×8, `Calent. 2` 42,5×5 y `Calent. 3` 50×3, con las efectivas prellenadas 60×10.
- [x] Backup **export real** por SAF: `gymapp-backup-2026-11-28.json` (45 KB) con `schemaVersion=6` y las 12 tablas; **import real**: se borró la rutina Pull Day y al importar volvió (3 rutinas, 5 sesiones, 78 series y las 2 prescripciones exactas).
- [x] Detalle de ejercicio: muestra `Cubre: Empuje horizontal`.
- [x] `./gradlew testDebugUnitTest assembleDebug` OK: **113 tests, 0 fallos** (42 nuevos: ProgressionEngine 18, WarmupPlanner 11, BackupCodec 12, migración 5→6).

### Evidencia visual

| Sugerencia de progresión | Calentamiento automático | Equipamiento y backup |
| --- | --- | --- |
| ![Progresión](img/progresion-sugerencia.png) | ![Rampa](img/calentamiento-automatico.png) | ![Equipo](img/ajustes-equipamiento.png) |

### Notas / límites

- El calentamiento automático se genera **al iniciar la sesión** (no hay pill para insertarlo después) porque las series se ordenan por id; si se quiere editar en caliente existe el pill `Calent.` por serie. Documentado como shortcut.

---

## 14. Iteración 2026-11-28 (Iteraciones B/C/D: semana real, inteligencia de rutina y plataforma)

### Alcance

Completar el resto del roadmap: WP3 (día perdido), WP4 (memoria de orden), WP5 (sustitutos por defecto), WP6 (cobertura de rutina), WP7 (récords y festejos), WP8 (volumen semanal y descarga), WP10 (notificación de descanso), WP11b (catálogo fino) y WP12 (sesión corta).

### Diseño aplicado

- **Dominios puros** (todos con tests): `MissedDayPlanner` (12), `OrderMemory` (12), `SubstitutionMemory` (9), `PatternCoverage` (15), `WeeklyVolumeAdvisor` (14), `ShortSessionPlanner` (11).
- **DB v7** (migración aditiva `6->7`): metadatos finos del catálogo (`plane`, `length`, `unilateral`, `resistanceProfile`, `technicalLevel`, `contraindications`), tabla `exercise_substitutions`, `routines.orderSuggestionDismissedAt`, `exercise_prescriptions.stagnantSessions` y prefs `celebrationsEnabled`, `deloadPending`, `missedPromptDismissedEpochDay`.
- **Home**: panel de volumen semanal por músculo (directas + sinergistas) con avisos; tarjeta de descarga cuando hay 2+ criterios; diálogo de sesión salteada en dos pasos (no fui / me olvidé / ya lo hice → 3 planes de recuperación con recomendación).
- **Sesión**: botón `Corta` por rutina (3-5 ejercicios compound-first, 2-3 series), notificación de descanso con cronómetro y acciones −15/+15/Saltar (canal `rest_timer`, permiso POST_NOTIFICATIONS pedido al primer descanso).
- **Fin de sesión**: si el orden real se repitió distinto en 2 de las últimas 3 sesiones, diálogo para guardarlo (silencio 28 días).
- **Builder**: panel de cobertura por slot (pasivo) + alertas de redundancia cuando ≥3 ejercicios comparten bucket `slot|plane|length|unilateral`.
- **Historial**: tarjeta `Récords` con el mejor 1RM por ejercicio y equivalencia divertida (respeta el toggle de festejos).
- **Sustituciones**: el diálogo de alternativa muestra cuántas veces usaste ese reemplazo y permite hacerlo permanente en la rutina.

### Verificación (emulador `medium_phone`, API 35, headless)

- [x] **Migración 6→7 real** sobre la base del emulador (v6 con datos): abrió sin crash, `user_version=7`, metadata fina en 32/32 ejercicios, tabla de sustituciones creada, prescripciones y datos intactos.
- [x] Home detectó la sesión pendiente (Pull Day) y mostró "¿No fuiste o te olvidaste de cargarla?"; con 0 días abiertos recomendó la opción C (frecuencia 1) y creó un entreno `Recuperación` con 3 compuestos de espalda a 1 serie.
- [x] Panel de volumen semanal visible en Home ("Pecho 10 dir · 0 sin").
- [x] `Corta` en Leg Day creó `Leg Day · corta` con 4 compuestos (2-3 series) y prellenado del historial.
- [x] Notificación de descanso: canal `rest_timer`, permiso pedido al primer descanso, notificación ONGOING con cronómetro visible y acciones −15/+15/Saltar.
- [x] Historial: tarjeta `Récords` con PRs (Press Banca 84 kg, Sentadilla 80 kg) y equivalencia ("1.5 elefantes").
- [x] Builder: panel `Cobertura de la rutina` con los slots cubiertos y sin falsos avisos de redundancia.
- [x] `./gradlew testDebugUnitTest assembleDebug` OK: **187 tests, 0 fallos** (los 73 nuevos de los dominios de B/C/D + migración 6→7).

### Evidencia visual

| Día perdido | Sesión corta | Récords |
| --- | --- | --- |
| ![Día perdido](img/dia-perdido.png) | ![Sesión corta](img/sesion-corta.png) | ![Récords](img/records.png) |

| Cobertura de rutina | Notificación de descanso |
| --- | --- |
| ![Cobertura](img/cobertura.png) | ![Notificación](img/notificacion-descanso.png) |

### Límites / deuda

- El diálogo de guardar orden y el flujo completo de "hacer por defecto" están cubiertos por tests de dominio y compilación, pero no se recorrieron por UI en el emulador (requieren 2-3 sesiones con orden alterado / 3 sustituciones).
- `Récords` muestra el PR actual; no guarda el PR anterior (el "anterior" requiere historial por ejercicio y quedó para otra iteración).
- La descarga sistémica sólo aparece con 2+ criterios reales (fallos de piso registrados + estancamiento), así que con datos normales puede no verse nunca.
- Con la metadata fina del catálogo, la redundancia real (≥3 en el mismo bucket) es poco frecuente: el panel informativo siempre muestra la cobertura, las alertas sólo cuando corresponde.

---

## 15. Iteración 2026-11-28/29 (gestión de rutinas + claridad del flujo de series)

### Pedido

1. Poder ver, editar, vaciar y borrar rutinas (hoy sólo se podían crear), sin perder el historial (nombre + ejercicios de cada sesión).
2. Poder tener semanas de 3/4/5 días y controlar el grupo activo ante un feriado.
3. Que no se sumen series sin querer (el "+ Serie" de la pill siguiente se confundía), que el ejercicio se dé por terminado visualmente y que agregar serie sea explícito.
4. Prellenado como guía gris (no texto real) para no confirmar sin querer.
5. RM doble: automático etiquetado y manual cuando existe.
6. Calentamiento como modo continuo, no por serie suelta.
7. RIR automático (0/1) aprendido del usuario.
8. Card más grande, carrusel abajo junto a la barra de navegación (sin hueco negro).
9. Festejo con dibujos (elefante, lancha, heladera...) y fuegos artificiales, apagable.

### Diseño aplicado

- **Nueva pantalla Rutinas** (`ui/RoutinesScreen.kt`) accesible desde Home, con Iniciar / Editar / Sesión corta / Vaciar ejercicios / Borrar y aviso de que el historial no se toca.
- **Builder en modo edición**: `RoutineBuilderScreen(editingRoutineId=…)` precarga nombre, ejercicios, orden, series, calentamientos y RIR; guarda con `updateRoutine` conservando el id (las comparaciones con sesiones anteriores siguen funcionando). Botón `Vaciar ejercicios de esta rutina` y `Guardar cambios`.
- **Borrar/vaciar** no tocan `workouts`/`workout_sets`; la sesión guarda su `title` y sus series, y los días del grupo quedan sin asignar (FK `SET_NULL`).
- **Variantes de semana**: `createGroupVariant(sourceGroupId, days)` crea un grupo `· 3d/4d/5d` repartiendo las rutinas en los primeros días abiertos; Home muestra chips para cambiar el grupo activo.
- **Flujo de series**: la pill siguiente se oculta en la última serie; `+ Serie` y `Serie extra` son acciones explícitas. Al terminar todas las series la card queda verde con `Ejercicio terminado`, `Siguiente ejercicio` y `Serie extra` fijos al pie de la card.
- **Modo calentamiento**: `warmupMode` transitorio; convertir la actual y las siguientes; al apagarlo la actual vuelve a efectiva; los calentamientos no disparan descanso.
- **Carga guiada**: las series nuevas se crean en 0 y la card muestra la sesión anterior en gris (placeholder); `Usar` aplica la sugerencia. RIR precargado con `learnedRir()` (moda de las últimas 40 series, fallback 1).
- **RM**: `RM auto <Epley>` siempre; si hay manual, `RM <manual> · auto <calculado>`.
- **Layout**: la card ocupa la altura disponible y reparte su contenido (con scroll de respaldo en pantallas chicas); el carrusel quedó fijo abajo, junto a la barra de navegación, sin hueco negro.
- **Festejo**: `VolumeFunFacts.fact()` devuelve texto + emoji (13 equivalencias: micro, elefante, auto, jirafa, lancha, vaca, oso, moto, heladera, persona, bolsa, disco, kilo) y `Celebration` muestra el emoji bailando con fuegos artificiales en loop; respeta el toggle de festejos.

### Verificación (emulador `medium_phone`, API 35, headless)


- [x] Rutinas: crear una rutina de prueba, editarla (precarga nombre y ejercicio), renombrarla a "Pecho Test", vaciarla (queda `0 ejercicios`) y borrarla; el Historial siguió con 5 sesiones.
- [x] Variantes: `4 días` creó `Push / Pull / Legs (3 días) · 4d` con 4 días asignados; al activarla Home mostró el grupo activo y los chips de semana.
- [x] Series: la pill siguiente se oculta en la última; `+ Serie` no aparece en la navegación; terminar el ejercicio pinta la card verde con "Ejercicio terminado" y los dos botones fijos.
- [x] Prellenado: la serie efectiva arranca vacía con "60" y "10" en gris; el RIR aparece preseleccionado en 2 (valor aprendido) y `RM auto -`.
- [x] Modo calentamiento: al prenderlo y completar 3 calentamientos agregó `Calent. 4 de 4` y se mantuvo ahí; al apagarlo volvió a `Serie 1 de 3`.
- [x] Al aplicar `Usar` en 3 series y completarlas, el resumen mostró 1980 kg y el festejo con 🚗 "1.4 autos" + fuegos artificiales.
- [x] `./gradlew testDebugUnitTest assembleDebug` OK: **189 tests, 0 fallos** (nuevos de emoji/equivalencias).

### Evidencia visual

| Rutinas | Semanas de 4 días | Card nueva / placeholders |
| --- | --- | --- |
| ![Rutinas](img/rutinas.png) | ![Grupos](img/grupos-variantes.png) | ![Placeholders](img/sesion-placeholders.png) |

| Modo calentamiento | Ejercicio terminado | Festejo |
| --- | --- | --- |
| ![Calentamiento](img/modo-calentamiento.png) | ![Terminado](img/ejercicio-terminado.png) | ![Festejo](img/festejo.png) |

### Límites / deuda

- El "Enter" del teclado en REPS no completa la serie (hay que tocar OK); queda como mejora de 1 toque.
- Las variantes de grupo se crean con nombre `· Nd`; si se crean dos con los mismos días quedan duplicadas hasta borrarlas desde Grupos.
- El festejo usa emojis del sistema (no arte propio); se puede reemplazar por imágenes/GIF cuando haya assets.
- Borrar una rutina deja los `workouts.routineId` apuntando a un id inexistente (no rompe nada, sólo no hay comparación por rutina en esas sesiones).

**Addendum 2026-11-29 (pedido del usuario):** se agregó "Saltear calentamiento" (borra los calentamientos pendientes y enfoca la primera efectiva), se reacomodó la card para que ocupe la altura con contenido más grande repartido (sin hueco vacío) y el carrusel quedó fijo abajo. Verificado en el Motorola Edge 60 Pro por ADB: banner "🔥 Calentamientos pendientes — Saltear" y tras tocar Saltear quedó en `Serie 1 de 8` con la sugerencia `85 kg × 7`.

---

## 16. Iteración 2026-11-29 (dos apps: principal y desarrollo + rutinas reales + descanso a pantalla completa)

### Pedido

1. Tener **dos apps instaladas**: `GymApp` de uso diario (limpia, la inicializa el usuario, no se le borran datos al actualizar) y `GymApp Dev` para pruebas (se puede vaciar/regenerar).
2. Cargar la **rutina real** en ambas: 4 días (Push lunes, Pull martes, Piernas jueves, Full Body viernes) y una variante de 5 días (Push/Pull/Legs/Push B/Pull B), con el gimnasio abierto lunes a viernes.
3. Al editar una rutina, poder ordenarla manualmente o aceptar una recomendación; que al terminar una sesión con orden distinto pregunte si mantenerlo.
4. En el descanso, mostrar **sólo el timer y saltar** (sin peso/reps ni acciones), que saltar pase a la serie siguiente y que no aparezca timer cuando no se descansa.
5. Sacar el botón de "serie siguiente": sólo se avanza con OK.

### Implementado

- **Flavors Gradle** `prod`/`dev` con `applicationId` distinto (`com.gymapp` / `com.gymapp.dev`) y label "GymApp Dev"; `BuildConfig.FLAVOR` decide el seeding.
- **Seed de rutinas** (`SeedCatalog.seedUserRoutines`): Push (intercalado pecho/tríceps/hombro: banca, pushdown, lateral polea, inclinado, tríceps sobre cabeza, pec deck), Pull, Piernas (con aductor), Full Body (9 ejercicios) y variantes Push B/Pull B; grupos **Semana 4 días** (Lun/Mar/Jue/Vie, activo) y **Semana 5 días** (Lun–Vie). Días abiertos por defecto lun–vie (`DEFAULT_OPEN_DAYS_MASK = 0b0011111`).
- **Catálogo 38** ejercicios: se agregaron Pec Deck, Press de Pecho en Máquina, Elevaciones Laterales en Polea, Extensión de Tríceps sobre la Cabeza (Soga), Curl en Polea y Aductor en Máquina (nuevo grupo `ADDUCTORS` y slot `HIP_ADD`). Los GIF de los nuevos reutilizan animaciones parecidas hasta tener arte propio.
- **Datos demo dev** (`DevDemoSeeder`): 24 sesiones de 6 semanas, 468 series, RIR/Fallo variables, nota y objetivo; **no** se siembran solos: se cargan desde Ajustes → *Datos dummies* (junto con las rutinas y grupos), y *Dejar todo limpio* los borra dejando sólo el catálogo.
- **Memoria de orden**: ahora alcanza con que la última sesión tenga un orden distinto para preguntar "¿Mantener el orden que usaste?"; el diálogo aparece después de cerrar el resumen.
- **Descanso a pantalla completa**: al completar una serie de trabajo la card muestra sólo `DESCANSO`, timer grande, `-15 s`, `+15 s` y `Saltar descanso`; al saltar/terminar avanza a la siguiente serie pendiente. Cuando no hay descanso no se muestra timer.
- **Sin botón "serie siguiente"**: se avanza únicamente con OK (y con `Saltar descanso` al terminar el descanso); queda `Serie anterior` para volver.

### Verificación

- [x] `:app:testProdDebugUnitTest` → **189 tests, 0 fallos**; `assembleProdDebug` y `assembleDevDebug` OK.
- [x] **Prod** instalada limpia en el Motorola: 38 ejercicios, rutinas `Push/Pull/Piernas/Full Body/Push B/Pull B`, grupos `Semana 4 días` y `Semana 5 días`, **0 sesiones**, onboarding pendiente para que la inicialice el usuario.
- [x] **Dev** instalada junto a la principal: 24 sesiones, 468 series, 6 rutinas, 2 grupos, 1 nota y 1 objetivo demo sembrados; onboarding completado en la prueba.
- [x] Descanso E2E en dev: al completar una serie sólo quedaron `DESCANSO 01:25`, `-15 s`, `+15 s` y `Saltar descanso`; al saltar pasó a `Serie 3 de 3` y reaparecieron peso/reps. El pill de serie siguiente ya no existe.

### Evidencia visual

![Descanso a pantalla completa](img/descanso-card.png)

### Límites / deuda

- Los GIF de los 6 ejercicios nuevos reutilizan animaciones existentes (placeholder); reemplazar cuando haya arte.
- El orden sugerido se prueba por dominio; en UI se verifica al terminar una sesión con ejercicios hechos en otro orden.
- `dev` y `prod` comparten código y Room schema; cambiar el schema requiere migración para `prod` (los datos reales). `dev` puede borrarse y reinstalarse.

### Addendum 2026-11-29 (pedido del usuario)

- **Producción sin debug:** el card "Debug: Simulador de días" quedó detrás de `BuildConfig.FLAVOR == "dev"` (igual que *Datos demo*). La app principal se reinstaló limpia: onboarding pendiente, 38 ejercicios, 6 rutinas, 2 grupos y **0 sesiones**.
- **Guardar entreno libre como rutina:** al finalizar una sesión con `routineId == null`, después del resumen aparece el diálogo *¿Guardar como rutina?* con nombre editable ("Entreno libre dd/MM"); guarda una rutina nueva con los ejercicios en el orden en que se completaron, sus series efectivas y calentamientos (probado E2E en dev: creó "Entreno libre 28/11" y quedó en la lista).
- **Fix:** un entreno libre sin ejercicios no tenía botón visible para agregar el primero (sólo el carrusel, que no se muestra vacío); ahora aparece *Agregar ejercicio* en el centro.
- **Ajuste posterior (2026-11-29):** la app **dev** ahora se instala **siempre limpia** (sin rutinas ni historial) y los datos dummies se cargan a demanda desde Ajustes → *Datos dummies*; *Dejar todo limpio* borra historial, rutinas y grupos (queda sólo el catálogo). La prod no cambia. Verificación: dev recién instalada con 0 rutinas/0 grupos/0 sesiones; tras *Cargar datos dummies* quedó 6 rutinas / 2 grupos / 24 sesiones / 468 series; tras *Dejar todo limpio* volvió a 0/0/0.

![Diálogo guardar entreno libre](img/guardar-entreno-libre.png)

### Addendum 2026-11-29 (feedback + releases)

- **Feedback en la app:** Ajustes → *Enviar feedback* (bug/idea/otro, contacto opcional). POST a Web3Forms con mensaje, versión, modelo de teléfono e idioma; llega a `gymappfeedback@gmail.com`.
- **Modo dueño:** una sola APK; en Ajustes se pega el código secreto (`ownerToken` de `keystore.properties`) y aparecen el panel *Features pedidas* y el disparo instantáneo. La release pública no lleva el código.
- **Agente de feedback:** automatizaciones de OpenCode con corrida diaria 09:00 y disparo cada 2 minutos para pedidos del dueño; runbook completo en [`FEEDBACK.md`](FEEDBACK.md).
- **Releases firmadas:** keystore local + `keystore.properties` (ignorados por git), `versionCode` derivado de `version.txt`, publicación con `tools/release/publish.ps1` a GitHub Releases e instalación/actualización con Obtainium.
- **Verificación:** 189 tests OK; `assembleProdDebug` y `assembleProdRelease` OK; feedback probado E2E desde la release en un emulador (llegó el mail con versión, dispositivo e idioma).
- **Una sola app (2026-11-29):** se eliminó el flavor `dev` y sus herramientas (datos dummies, simulador de días, `tools/dev`). Queda `prod` con el modo dueño en Ajustes.

## 17. Iteración 2026-12-06 (W8: cierre de issues #26-#34, 5b y release 0.3.8)

### Alcance

- Issues #26-#34 y pedido 5b: card sin scroll (#26), reordenar carrusel con long-press (#27), calentamientos sin precarga y preferencia *Anotar calentamientos* (#28 y 5b), teclado sobre la card (#29), sugerencia anclada a la sesión (#30/#32), idea de ejercicio propio (#31), foco al cerrar ronda de superserie (#33) y dropset (#34).
- W7b terminó el alta de dropset en la card y su caso directo en emulador; el feature quedó completo.

### Decisiones

- Los casos E2E viven en `tools/e2e/cases/issue_*.py` y se cargan por descubrimiento dinámico (`--cases`).
- `reset_app(driver)` deja estado determinista (`pm clear`, onboarding ES, permiso de notificaciones) al inicio de los casos que lo necesitan. Elimina borradores y sesiones residuales.
- Cada fila de la matriz W8 apunta a su caso y canal. #34 tiene E2E (`issue_34.py`) más cobertura `JVM-Domain`.
- El dropset quedó terminado: serie padre + Drop 1/2 sin descanso, volumen propio sin serie efectiva extra, sin PR y visible en historial.

### Diagnóstico del flow base `workout` (W6b)

El fallo `Expected 2 working series in header, got: [01:21 • 1 series • 400 kg]` era del harness, no de la app. La card avanzaba a un calentamiento y el harness escribía kg/reps ahí; `VolumeCalculator` sólo suma `WORKING`. Ahora el flow saltea pendientes, navega a una `Serie` real antes de escribir, espera las 2 series efectivas y calcula la carga PR sobre la card enfocada (y sobre la DB debug) para no depender del historial previo.

### Verificación

- `gradlew :app:assembleProdDebug`: **BUILD SUCCESSFUL**; `adb install -r`: **Success**.
- `gradlew :app:testProdDebugUnitTest --rerun-tasks`: **239 tests, 0 fallos**.
- `python tools/e2e/adb_e2e_verify.py --self-test`: **PASS**.
- `python tools/e2e/adb_e2e_verify.py --flow workout --skip-install --cases`: **PASS**, 7/7 casos (`issue_26_29`, `issue_27`, `issue_28_5b`, `issue_30_32`, `issue_31`, `issue_33`, `issue_34`).
- `--flow all --skip-install`: onboarding, panel, exercises, builder y workout **PASS**. `adaptive` falla en la aserción legacy `Saved session note not visible in HistoryScreen`: el caso crea una nota de sesión (`session_notes`), que se ve en Objetivos/Notas y en los tooltips de gráficos, pero Historial sólo pinta `workouts.notes`; el caso busca el tipo equivocado. Queda como deuda del harness legacy, no de la app.
- Release `0.3.8` publicada con este cierre.

### Evidencia visual

![Card compacta con teclado](img/teclado-card.png)
![Toggle Anotar calentamientos](img/ajustes-calentamientos.png)
![Carrusel reordenado](img/carrusel-reordenado.png)
![Dropset en sesión](img/dropset-sesion.png)
![Dropset en historial](img/dropset-historial.png)

### Archivos de esta fase

- `tools/e2e/adb_e2e_verify.py` y `tools/e2e/cases/*` (reset determinista, selectores y casos).
- `tools/e2e/E2E_TEST_MATRIX.md`, `docs/PROYECTO.md`, `docs/FUNCIONALIDADES.md`, `docs/ROADMAP.md`, `docs/OPERACION.md`.
- `feedback/features.json`, `version.txt` (0.3.8), `.gitignore` (`tools/e2e/artifacts/`).
- Capturas en `docs/img/` (`teclado-card`, `ajustes-calentamientos`, `carrusel-reordenado`, `dropset-sesion`, `dropset-historial`).

---

## 18. Iteración 2026-12-10 (P0 aire externo de la card, auditoría E2E, gate y release 0.3.9)

El ciclo anterior cerró 8 commits (`c46b2f3..535739b`). Esta iteración cubre `535739b..06e5ef3`.

### Pedido

1. **P0**: la card de la serie activa dejaba 200-250 dp de vacío negro arriba y abajo (entre el header y el carrusel); había que llenar el alto real.
2. **Auditoría E2E**: eliminar falsos verdes con pruebas de mutación.
3. **Gate de release**: que no publique si el E2E no es confiable.
4. **Velocidad**: medir emulador, Gradle y harness antes de cambiar nada.
5. **Release 0.3.9**: publicar y verificar el APK.

### Causa y fix del aire externo

El fix `d403218` sacó el aire de adentro de la card, pero la card medía su contenido y un `Box` con `contentAlignment = Center` la centraba en el slot con `weight(1f)`: el hueco quedó afuera. El fix `f10c68b` deja el `Box` sin centrado; la `Card` y la `Column` raíz usan `fillMaxSize`, y la `Column` de contenido lleva `weight(1f)` + `Arrangement.SpaceBetween` (`SpaceEvenly` en descanso). Los paddings quedan intactos (10 dp vertical) y no hay scroll interno.

Mediciones con el caso `issue_35_card` a densidad real de `wm density` (420 dpi, screenshot 1080x2400):

| Medición | Card y1..y2 (px) | Gap arriba (dp) | Gap abajo (dp) | Interno (dp) | Resultado |
|---|---|---|---|---|---|
| Antes | 935..1649 | 141.3 | 136.0 | 6.1 | ROJO |
| Después | 615..1969 | 19.4 | 14.1 | 6.1 | PASS |
| Después, fuente 1.3x + gestos (`navigation_mode=2`) | — | 19.8 | 14.1 | 6.1 | PASS |

Topes del caso: `top <= 26 dp`, `bottom <= 20 dp`, interno entre -6 y 14 dp. El caso imprime los tres valores y la fuente del ancla.

Capturas del antes y después:

![Card de la serie sin aire externo](img/card-serie-sin-aire.png)

![Card de la serie sin aire externo, fuente 1.3x](img/card-serie-sin-aire-fuente-grande.png)

La captura del antes es un artefacto no versionado: `tools/e2e/artifacts/fail_case_issue_35_card.png`.

### Auditoría E2E

Falsos verdes corregidos:

| Caso | Falso verde | Corrección |
|---|---|---|
| `issue_31` | Tocaba el texto "Enviar como idea" (no clickable) y nunca marcaba el checkbox. | Busca el control marcable y exige `checked`. |
| `issue_27` | Nombres de cards vacíos comparaban igual. | Exige nombres no vacíos y distintos. |
| `issue_home_19` (antes `issue_19_home`) | "grupo de rutinas activo" (`NO_ACTIVE_GROUP`) satisfacía el resumen del scheduler. | Patrón eliminado; se renombró para correr después de los casos que usan historial porque resetea la app (`issue_rest_alarm` cierra la suite y también resetea). |
| `issue_35_warmup` | `calent.\|warmup` matcheaba el content-desc del toggle. | Detecta la etiqueta central `Calent. N de M` / `Serie N de M`; la notificación exige un `NotificationRecord` de `com.gymapp` con canal `rest_timer_v2` y título de descanso (no cualquier `channel=`). |
| `issue_34` y `issue_28_5b` | Esperas por `live_volume_bar` (texto que también existe en Home). | Reemplazadas por `complete_set_btn`. |
| `discover_cases` | Un caso que no cargaba hacía WARN + skip. | Ahora RAISE; `check_logcat_crashes` falla si adb/logcat no responde. |
| `reset_app` | No despertaba la pantalla antes de limpiar. | `KEYCODE_WAKEUP` + `wm dismiss-keyguard`; `issue_rest_alarm` despierta en el `finally`. Lo destapó la mutación de #19: un caso que fallaba con el dispositivo dormido hacía fallar el siguiente por timeout de Home. |
| `issue_28_5b` | Tocaba el título de la card activa (abre el detalle) y el diálogo tapaba la sesión; el `finally` tapaba el error original. | Agrega un ejercicio ausente de la sesión (press de banca como primera opción), cierra overlays, sólo toca la fila del carrusel (`y >= 0.75`) y no enmascara el error original. |
| `issue_30_32` | Dependía de una DB sucia y el hero cambiaba de rutina al finalizar; mandaba Back a ciegas y salía a la launcher. | Resetea, siembra una sesión completada (completa una serie, finaliza y guarda), rearranca la MISMA rutina desde la lista y evita Back ciego al cerrar el resumen. |
| `issue_35_card` | Sólo medía el aire interno. | Mide los dos gaps externos con densidad real y falla con el layout centrado. |

Pruebas de mutación (reintroducir el bug a mano y correr el caso; todas RED por el motivo esperado):

| # | Mutación | Caso | Resultado RED esperado |
|---|---|---|---|
| 1 | Aire externo (`WorkoutScreen.kt` de `535739b`) | `issue_35_card` | top 141.3 / bottom 136.0 dp |
| 2 | Prefill sólido (quitar `isWorkingSet()` del init de kg/reps en la card) | `issue_35_warmup` | "el calentamiento debe abrir con el campo de PESO vacío, pero trae texto real precargado: '40'" |
| 3 | Descanso sólo en efectivas (agregar `updated.isWorkingSet()` al arranque del rest) | `issue_35_warmup` | timeout esperando Saltar descanso tras completar el calentamiento |
| 4 | Toggle no autoritativo (sacar la limpieza de `setLogWarmupSets(false)`) | `issue_35_warmup` | "con 'Anotar calentamientos' apagado la serie actual sigue siendo calentamiento: Calent. 2 de 2" |
| 5 | Aviso sin alarma (`RestFinishedAlarm.schedule` no-op) | `issue_rest_alarm` | "no hay alarma pendiente de RestFinishedReceiver tras programar el descanso" |
| 6 | Alarma sin notificación (`RestFinishedReceiver` no-op) | `issue_rest_alarm` | "no apareció la notificación del canal rest_finished_v1 al terminar el descanso con la pantalla bloqueada" |
| 7 | Déficit #19 (sacar el filtro de slots previos al tracking en `AdaptiveScheduler`) | `issue_home_19` | el reset falla porque Home muestra "Sesión salteada / Te quedó pendiente: Push, Pull" en lugar del hero (el bug cambia la pantalla; el caso se pone rojo) |

Controles verdes en el código final: `issue_35_warmup`, `issue_home_19`, `issue_rest_alarm`, `issue_28_5b`, `issue_30_32`, `issue_35_card`.

### Gate

Bugs encontrados y corregidos:

- `gate.ps1` corría `--fresh --cases --flow workout`; con `pm clear` la app queda en el onboarding y `flow_active_workout/_go_home` moría en `wait_for(hero)`. El gate nunca podía pasar. Fix `67f2b0e`: con `--fresh` y flow distinto de onboarding, `main()` llama `reset_app(driver)` (onboarding ES + telemetría + Home).
- `publish.ps1` imprimía "Publicado" aunque `gh release create` fallara (PowerShell no corta por exit code de un comando nativo). Fix `d7adeca` + `61defbf` (`${tag}`).

`gate.ps1` exige: casos > 0; `# [PASS] Case == # archivos issue*.py` (un caso salteado no da verde); boot completo (`sys.boot_completed=1`) y package manager listo.

Pruebas del gate:

| Escenario | Resultado |
|---|---|
| Sin emulador | exit 1 "Sin emulador/dispositivo ADB" (13.9 s), sin tag/release/APK |
| Caso rojo intencional `issue_00_red` (commit temporal, revertido) | exit 1 en el caso (162.7 s), sin tag/release |
| Sin casos (dir movido) | exit 1 "No hay casos E2E" |
| `gate.ps1 -SkipE2E` | imprime warning explícito (publish nunca lo usa) |

Publicación real 0.3.9: gate OK (unit + build debug + E2E), 11/11 casos PASS (el gate valida `passCount == 11`), wall 1343 s.

### Velocidad

- **Emulador**: `uiautomator dump` 2.07 s con `-gpu swiftshader` y 2.07 s con `-gpu host` (tras asentar; el primer dump tras boot fue más ruidoso). No hay mejora: se mantiene swiftshader. El flow workout hace 61 dumps (~165 s).
- **Gradle**: `testProdDebugUnitTest --rerun-tasks` con daemon detenido: 86.6 s sin cache; 94.3 s el primer store con configuration cache; 70.1 s reusando (-18%). AGP 8.8/KSP lo soportan y `assembleProdRelease` quedó verde. `parallel`/caching/heap 4 GB no mostraron mejora medible y se revirtieron; heap queda 2 GB.
- **Harness**: se agregó contador de dumps y `wait_for_hierarchy` para reusar el dump del check. `issue_35_card` pasó de 14 a 13 dumps (~40.8 s a 39.1 s). El resto ya hacía una lectura (dump+pull) por poll; captura de pantalla sólo al fallar (más la evidencia deliberada del lockscreen en `issue_rest_alarm`).
- No se tocó el alto del carrusel.

### Release 0.3.9

- `version.txt` 0.3.9 (`versionCode` 309). Tag `v0.3.9`. Asset único `GymApp.apk`, 3.945.116 bytes.
- SHA256: `166c3cf73becf1cc9d5e97a9ad3e8fc3029e2315b08221805bf3b143de906b7a` (coincide el asset descargado, el APK local de release y el digest de GitHub).
- `https://github.com/frangcisneros/gym-app/releases/latest/download/GymApp.apk`: 302 → `/download/v0.3.9/GymApp.apk` → 200, mismo tamaño. `apkanalyzer`: version-name 0.3.9, version-code 309.
- No hay teléfono físico por adb. En el emulador se desinstaló la build debug para instalar la release (se perdieron los datos de prueba del emulador); abrió en frío en 1177 ms con `MainActivity` enfocada.

### Pendientes y riesgos

- #20 abierto y #21 (`snjsjsks`) sin tocar.
- Con fuente 1.3x el carrusel recorta la tercera línea de sus cards (preexistente, fuera de la card).
- `SpaceBetween` reparte el sobrante: en tablets muy altas los gaps internos podrían crecer (>40 dp); en 1080x2400 quedan ~15-20 dp.
- La verificación negativa de #19 falla en el reset (Home muestra el prompt de sesión salteada), no en la lista FORBIDDEN: cubre el bug pero no ejercita esos patrones.
- El gate depende de un emulador sano: un SystemUI en ANR al boot puede hacer fallar el reset (se agregó espera de boot; si pasa, reintentar).
- El emulador quedó con la release instalada: el próximo E2E debe desinstalar antes de instalar el APK debug (firmas distintas).

---

## 19. Iteración 2026-12-10 (E2E: costo por lectura y aceleración)

### Pedido
Francisco: "al final mejoraste el e2e para que sea mucho mas rapido? hacelo" y después "no, mejoralo ahora, retrasemos la nueva version".

### Costo por lectura
- `uiautomator dump` tarda 2.30-2.41 s con `--compressed`; el `time` del dispositivo da 2.32 s con 0.17 s de CPU: ~2.15 s son espera (arranque del proceso + conexión de accesibilidad), no disco.
- El `cat` posterior cuesta 0.05-0.08 s; `exec-out uiautomator dump /dev/tty` entrega el XML directo en 2.31 s (ahorra el cat, no la espera).
- Animaciones en 0 (`window/transition/animator_scale`) no cambian el tiempo (2.43 s); `--compressed` contra normal tampoco (2.49 s).
- Lector persistente: el `uiautomator runtest` viejo no corre en API 35 (`NoClassDefFoundError android.test.RepetitiveTest`). La ruta AndroidX quedó implementada (`DumpServerTest` + `tools/e2e/fast_dump.py` + `--fast-dump`; APK androidTest 419 KB). La primera corrida falló con "DumpServer cerro la conexion": el `dumpWindowHierarchy` del test tiró y cerró el socket; falta depurar la excepción antes de medir el ms por lectura.

### Lecturas por caso
- Contadores en el harness (`[PASS] Case ... (N dumps)`). Gate verde 11/11 en AVD rw: flow workout 53; `issue_26_29` 8; `issue_27` 9; `issue_28_5b` 83; `issue_30_32` 66; `issue_31` 19; `issue_33` 33; `issue_34` 62; `issue_35_card` 12; `issue_35_warmup` 44; `issue_home_19` 8; `issue_rest_alarm` 50. Total 453.
- Topes duros `MAX_CASE_DUMPS`/`MAX_FLOW_DUMPS` (medido + margen): un caso que se dispara falla con "regresion de lecturas".
- `issue_28_5b` ahora resetea al inicio: dependía del carrusel/orden que dejaba `issue_27`.

### Paralelismo
- `gate.ps1` corre 3 shards cuando ve 3 dispositivos (`--case` por grupo, flow base en el primero) y exige 11/11; con menos cae al modo secuencial.
- En esta máquina los clones `-read-only` del mismo AVD no arrancaron (8+ min sin adb). Para 3 en paralelo hacen falta AVDs separados; el userdata del `medium_phone` pesa 7,8 GB, así que clonarlo es caro. El wall de 3 shards no se pudo medir: queda pendiente de infraestructura.
- Secuencial medido antes: gate 1343 s (11/11, release 0.3.9). Ahora: **1192 s** (11/11) y una corrida previa de 1239 s (11/11), las dos en el mismo AVD rw. `issue_30_32` quedó corregido (al cerrar el resumen la app queda en Entreno y se arranca la rutina desde ahí).

### Estimaciones
- Migrar los 11 casos a `connectedAndroidTest` + `ComposeTestRule`: 3-5 días de trabajo; el gate bajaría a ~3-5 min (sin Accessibility por check). No se arrancó.
- Lector persistente AndroidX: 2-4 h; ~2x por lectura.

### Estado
- La ronda de botones altos / 0.3.10 quedó parkeada en `wip/botones-card` (05567d2, pusheada): filas dinámicas con weights, 48 dp, capturas y caso E2E medido; falta el gate completo y publicar.
- Lector AndroidX: implementado; la corrida falla en el test ("DumpServer cerro la conexion") antes de medir. Sharding: el gate tiene 3 shards pero no se midió (los clones read-only del mismo AVD no arrancaron; los AVDs separados no se crearon). Mutaciones: no se re-corrieron.
- #20 abierto, #21 sin tocar.
## 20. Iteración 2026-12-11 (E2E Kotlin estable: finders, Room y prefs fuera de main)

### Pedido
Cerrar la intermitencia de `Issue35WarmupTest`, medir una segunda corrida completa 11/11 y dejar las 7 mutaciones en rojo real contra la suite Kotlin.

### Causa raíz (medida, no supuesta)
- **Finders de UiAutomator.** Con el label `Calent. 1 de 1` ya pintado, `device.findObjects(By.text(...))` devolvía 0 y `Until.findObject` seguía sirviendo la jerarquía cacheada: el caso esperaba 20 s un texto que estaba en pantalla. Además un label viejo hacía pasar `waitForAny(posWarmup)` en verde.
- **Assert de marcado global.** Contaba calentamientos de toda la sesión: un warmup pendiente de otro ejercicio hacía pasar el toque aunque no hubiera reescrito el set enfocado.
- **SharedPreferences en el hilo principal.** StrictMode midió `DiskReadViolation` de 621-1231 ms por arranque en `UsageLogger.shouldShowPrompt` (composición de `GymApp`) y en `GymViewModel.restoreRestTimerIfPending` (init del VM); 40 launches en la suite. Esos stalls de main retrasaban las recomposiciones y empujaban los labels contra los topes.

### Fix
- `E2EBase.anyMatch` enumera `nodes()` y matchea en proceso con `patternFor`; `waitForAny` es un poll sobre esa lectura. `Issue35WarmupTest` decide el tipo de serie por Room (`focusedWarmups()`/`awaitWarmups`, scopeado al primer ejercicio con series pendientes) y espera labels con `awaitLabel`/`awaitNode`. `Issue34Test.findBySmallScroll` espera el detalle antes de barrer. `anyMatchGlobal` cubre los diálogos del sistema, que quedan fuera del filtro por paquete.
- App: `UsageLogger.getLevel` sin disco (nivel cacheado; chequeo de nivel dentro del hilo de I/O), `GymApp` resuelve el prompt de telemetría en `Dispatchers.IO`, `restoreRestTimerIfPending` lee y limpia prefs en IO.
- Artefactos de fallo: el TestWatcher escribía en el sandbox de `com.gymapp` desde el proceso de test (no puede); ahora usa `instrumentation.context.filesDir` (`com.gymapp.e2e`) y los dumps existen.

### Mediciones
- `Issue35WarmupTest` dirigido: 3/3 (`OK (1 test)`, 96-116 s). Con los anclajes `^...$` restaurados y `Issue285bTest` (matcher global): 2/2 en 228,6 s.
- Suite completa en 1 AVD: **12/12 en 816,9 s** y **12/12 en 693,6 s** (mismo build de app; el AVD explica la diferencia). Antes de los finders nuevos: 553,7 s en 11/11.
- Mutaciones (`tools/e2e/mutaciones.ps1`, reporte en `e2e/build/mutaciones.md`): **7/7 en rojo por el motivo esperado** — aire externo 19,6 s · prefill sólido 41,6 s · descanso sólo en efectivas 54,5 s · toggle no autoritativo 78,0 s · aviso sin alarma 36,2 s · alarma sin notificación 110,8 s · déficit #19 23,2 s.

### Estado
- Pendiente: wall shardeado en 3 AVD con los finders nuevos; el costo por lectura subió (694-818 s contra 553,7 s) porque `anyMatch` enumera el árbol, y `awaitWarmups` copia la DB cada 200 ms (optimización obvia: intervalos más largos y una sola copia por muestra).
- Los patrones de label (`posWarmup`/`posWorking`) volvieron a estar anclados con `^...$`: el problema era el finder, no el texto.
---

## 21. Iteración 2026-12-13 (card por filas dinámicas y release 0.3.10)

### Pedido
Francisco: "los botones han quedado todos finitos, tambien deberian ser altos para ocupar todo el espacio vacío, y ser mas faciles de pulsar" y "que esto sea dinamico, asi si agregamos mas cosas no se rompe a futuro el diseño, que dinamicamente rellene bien todo".

### Diseño del reparto
La card de la serie activa declara sus filas desde el estado (`title`, `nav`, `variants`, `values`, `extras`, `rir`, y las opcionales `comparison`, `suggestion`, `finished`, `pendingWarmups`, `total`, `history`, `tip`). La matemática vive en `app/src/main/java/com/gymapp/ui/CardRowPlan.kt` (Kotlin puro, sin Compose) y el mapeo a UI en `WorkoutScreen.kt`:

- Cada fila pide un `weight`; el alto se reparte **proporcional** sobre el alto real disponible (sin alturas fijas por fila, sin suponer cuántas filas hay). Agregar o quitar una fila reacomoda todo.
- Piso duro: 48 dp en toda fila táctil (`MIN_TOUCH_ROW_DP`), 26 dp en filas sólo de texto. Ningún intento devuelve un control por debajo de 48 dp.
- El sobrante va a las filas que estiran (`stretch`), nunca a los gaps: el gap es fijo (10/8/6/4 dp según espacio) y `sum(altos) + gap·(n-1) = disponible`.
- Si los mínimos no entran, se compacta por prioridad documentada: textos secundarios (1) → variantes de carga (3) → banners (2) → navegación de series (4). Núcleo (título, PESO/REPS, extras, RIR) nunca se oculta y el texto principal no se recorta.
- Sin scroll interno y sin `SpaceBetween` (la mutación 8 lo reintroduce y el E2E la mata).

### Medición 1080x2400 / 420 dpi, fuente 1.3x, navegación por gestos

Bandas verticales medidas por `Issue35CardTest` con la densidad real de `wm density`. Una banda puede agrupar más de un nodo de la misma fila (etiqueta + campo), por eso la tabla compara "alto asignado por el plan" con "banda medida":

| Fila (0.3.10) | Alto asignado (dp) | Banda medida (dp) | Gap previo (dp) |
|---|---|---|---|
| `title` | 55,1 | 55,2 | 6,1 (borde superior) |
| `nav` | 53,9 | 53,7 | 8,0 |
| `variants` | 53,9 | 53,7 | 8,0 |
| `values` (PESO/REPS) | 63,3 | 21,7 (etiquetas) + 48,0 (campos) | 9,9 / 0,0 |
| `extras` (Fallo/RM/+Serie/Quitar) | 54,5 | 54,5 | -0,4 |
| `rir` | 54,5 | 54,5 | 8,0 |

Card: y=953..1969 px (387 dp), `available` 375,0 dp, gap del plan 8,0 dp, sobrante 12,2 dp, `min_alto_tactil` 48,0 dp. Con el teclado abierto (modo lean) el plan deja `title=48,0; values=48,0; extras=48,0; rir=48,0`: antes de esta iteración el título bajaba a 26 dp aunque su nombre es tocable.

Antes (0.3.9, mismas bandas, 7 filas): 48,4 / 48,4 / 48,0 / 22,5 / 48,0 / 48,0 / 48,0 con gaps 4,6 / 19,0 / 11,4 / 20,6 / 0,0 / 13,3 / 7,6.

- Huecos inter-fila: 76,5 dp en total antes (máximo 20,6) contra 39,9 dp después (máximo 9,9).
- Filas táctiles: 48 dp de piso y hasta 63,3 dp (`values`, el mayor peso) absorbiendo el sobrante.
- Sobrante dentro de la card: 3,8 dp antes, 12,2 dp después (tope 20 dp).
- Gaps externos: arriba 19,8 dp, abajo 14,1 dp, interno 6,1 dp (topes 26/20/14).

Capturas del primer corte del layout (rama `wip/botones-card`, antes del ajuste de sobrante y del orden de compactación):

![Card por filas altas](img/card-filas-altas.png)

![Card por filas altas, fuente 1.3x](img/card-filas-altas-1.3x.png)

### Fila extra (reparto dinámico)
Experimento con una fila `probe` inyectada a propósito (revertida antes de commitear, `app/**` sin cambios): 7 filas, todas las táctiles >= 48 dp (48,0-87,2 dp), huecos <= 8,0 dp, sobrante 11,8 dp. El reparto se reacomodó solo, sin tocar pesos ni constantes.
### Tests
- `CardRowPlanTest` (JVM, 7 tests): reparto exacto, N vs N+1, compactación por prioridad, piso de 48 dp en el extremo, fila sin estiramiento en su mínimo y `allocateHeightsDp` con floats no redondos.
- `Issue35CardTest` (E2E): mantiene los tres gaps y agrega bandas por fila (piso táctil 48 dp, hueco entre bandas <= 12 dp, aire en bordes <= 14 dp, sobrante <= 20 dp) sin asumir posiciones ni cantidad de filas.
- Mutación 8 (`SpaceBetween` + `.heightIn(max = 44.dp)`): reintroduce el layout finito y el caso queda rojo por el piso táctil.

### Gate
- `gate.ps1` estaba roto en HEAD: `$apk` y `$e2eCount` nunca se definían, así que el script corría el E2E contra la app ya instalada en el device (build viejo) y moría al final con `$total -ne $null`. Ahora define ambos, valida la existencia de los tres APK antes de tocar el device y corta si un `adb install` devuelve error.
- Regla nueva en `docs/reglas-deterministas.md` con sus tres chequeos.

### Release 0.3.10

## 22. Iteración 2026-12-15 (suite UI JVM: Robolectric + Compose + Room in-memory)

La suite principal de tests de UI pasa a correr en la JVM, sin emulador, y `:e2e` queda como legacy de device (sin decisión de borrado).

- Spike aprobado y luego migración completa de los 13 casos de `:e2e` a `app/src/test/java/com/gymapp/ui/e2e/` (base `RobolectricE2eBase.kt`): `GymApp` + `GymViewModel` reales sobre `GymDatabase` in-memory, selectores/acciones de Compose semantics, SQL directo contra Room y `relaunchApp()` en lugar de `pm clear`/`force-stop`. 12 casos activos; `LayoutAuditTest` sigue `@Ignore` por issue #58 (mismo fallo en JVM, umbrales sin aflojar).
- Stage nuevo `bash tools/release/gate.sh jvm [-c regex]` (sin emulador, reutiliza `tools/release/cases-map.json`; `fast` ya corre la suite por vivir en `:app:testProdDebugUnitTest`). `case`/`full` de `:e2e` siguen iguales.
- Medición punta a punta: `gate.sh jvm` **12/12 OK en 60 s wall** (suma 58,6 s; media 4,9 s/caso; un caso ~11-18 s con Gradle). Referencia legacy `:e2e` full 2026-12-14: 12/12 OK en **557 s** en 3 shards, más build/instalación/reset/emulador (~9x).
- Lo que sigue necesitando device se documenta en [`UI-JVM-MIGRATION.md`](UI-JVM-MIGRATION.md): pantalla apagada/lockscreen/appops reales (`IssueRestAlarm`), IME/animaciones reales (`Issue2629`), notificación lockscreen (`Issue35Warmup`), capturas visuales. En JVM se cubren con `ShadowAlarmManager`, `NotificationManager` e insets IME inyectados.
- Documentación actualizada: `OPERACION.md`, `EMULADOR.md`, `reglas-deterministas.md`, `ROBOLECTRIC-SPIKE.md`, `ROADMAP.md`, `HANDOFF.md`, `GEMINI.md`.
