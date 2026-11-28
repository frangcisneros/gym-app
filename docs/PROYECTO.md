# GymApp — Documento de proyecto

> Estado vivo del proyecto. Actualizar este archivo en cada iteración, el mismo día.
> Última actualización: **2026-11-28**

## 1. Qué es

Tracker de entrenamientos offline-first para Android, inspirado en Hevy. Kotlin + Jetpack Compose + Material 3, Room para persistencia local. Sin backend ni cuentas.

- Repo: `C:\\Users\\Francisco\\Documents\\Github\\gym-app`
- APK debug: `app\\build\\outputs\\apk\\debug\\app-debug.apk`
- Dispositivo de prueba: Motorola Edge 60 Pro por ADB inalámbrico (`adb devices`)

## 2. Stack y comandos

> Entorno de pruebas (emulador, AEHD, capturas, datos demo): [`docs/EMULADOR.md`](EMULADOR.md).

| Pieza | Versión / nota |
| --- | --- |
| Kotlin | 2.x, JVM 21 |
| Compose BOM | Material 3, Compose UI |
| Room | KSP, DB version **5** |
| Coil | GIFs locales de `assets/exercises` |
| minSdk / targetSdk | 26 / 35 |

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## 3. Arquitectura

MVVM en un solo módulo.

```
app/src/main/java/com/gymapp/
  MainActivity.kt            -> setContent { GymTheme { GymApp(vm) } }
  GymApplication.kt          -> crea la DB
  data/
    Entities.kt              -> entidades Room + enums
    GymDao.kt                -> consultas y transacciones
    GymDatabase.kt           -> versión 4, migraciones, seed
    SeedCatalog.kt           -> catálogo de ejercicios y rutinas iniciales
    AppClock.kt              -> reloj lógico (debug day offset)
    GymTypeConverters.kt
  domain/                    -> lógica pura y testeada
    WorkoutMath.kt           -> 1RM, volumen, duración, discos
    VolumeCalculator.kt      -> volumen por músculo
    RoutineOrderer.kt        -> presets de orden de rutina
    AdaptiveScheduler.kt     -> agenda semanal adaptativa
    AlternativeExerciseEngine.kt
    GoalEvaluator.kt
    PrDetector.kt
    SessionComparison.kt     -> (nuevo) comparación contra sesión anterior
    VolumeFunFacts.kt        -> (nuevo) equivalencias graciosas del volumen
  ui/
    GymApp.kt                -> navegación + resumen al finalizar
    GymViewModel.kt          -> estado único (GymUiState) y acciones
    WorkoutScreen.kt         -> sesión activa
    MainPanelScreen.kt       -> home / onboarding
    HistoryScreen.kt         -> historial y gráficos
    ExercisesScreen.kt       -> catálogo
    ExerciseGif.kt           -> miniatura + detalle de ejercicio
    ProgressChart.kt         -> (nuevo) gráfico reutilizable por ejercicio
    RoutineBuilderScreen.kt
    RoutineGroupsScreen.kt
    GoalsAndSettingsScreens.kt
    Theme.kt                 -> GymColors
```

### Flujo de estado

`GymDao` expone `Flow`s -> `GymViewModel` combina `coreFlow` + `domainFlow` + `transientFlow` -> `GymUiState` -> pantallas Compose. No hay estado de sesión fuera de Room: la sesión activa es un `workout` con `finishedAt = NULL` y sus `workout_sets`.

## 4. Modelo de datos (Room v6)

| Tabla | Rol |
| --- | --- |
| `exercises` | catálogo (ES/EN, músculos primarios/secundarios, GIF, alternativas, **`slot` de patrón/ángulo** desde v6) |
| `routines` / `routine_exercises` | rutina y su orden (`sortOrder`), series objetivo, descanso, RIR objetivo, **`warmupSets` (calentamientos planificados, no cuentan como efectivas)** |
| `workouts` | sesión; activa si `finishedAt IS NULL` |
| `workout_sets` | serie: peso, reps, tipo (trabajo/calentamiento/aproximación), fallo, RIR, RM manual, `replacedFromExerciseId`, **`completedAt`** |
| `exercise_prescriptions` | **v6**: target de la próxima sesión por ejercicio (`weightKg`, `repsMin/Max`, `rirTarget`, `failedFloorLastSession`); es una caché derivada, se puede borrar |
| `user_preferences` | idioma, onboarding, días de gimnasio, grupo activo, offset de debug, `autoAdvanceOnComplete`, `rememberWarmupSets`, y **v6**: `progressionSuggestionsEnabled`, `autoWarmupPercent`, `barWeightKg`, `incrementBarKg`, `incrementDumbbellKg`, `incrementMachineKg` |
| `routine_groups` / `routine_group_slots` | split semanal por día |
| `day_overrides` | descanso manual, gimnasio cerrado, rutina forzada |
| `session_notes` | notas etiquetadas por día/sesión |
| `goals` | objetivos por ejercicio o rutina |

Migraciones: `2->3` (enriquecimiento), `3->4` (`completedAt`), `4->5` (`warmupSets` + dos toggles) y `5->6` (`exercises.slot`, seis columnas de progresión/equipo en `user_preferences` y tabla `exercise_prescriptions`).
Nunca editar una migración publicada: agregar una nueva y subir `version`.

## 5. Funcionalidades actuales

- **Home**: rutina sugerida según agenda, grupos semanales, estado (al día / recuperable / descanso), inicio de rutina o entreno libre.
- **Sesión activa**: card enfocada con **una serie por vez**. Pills en una fila: `Serie anterior` (oculta en la primera serie), `Serie X de Y` (para calentamiento: `Calent. X de Y`, numeración aparte), `Serie siguiente` (en la última dice `+ Serie` y agrega una), `Calent.` (marca/desmarca la serie actual) y el check OK. Debajo: DESCANSO, PESO y REPS grandes con "serie ant" y "sesión ant", y la fila `Fallo` + chips de `RIR` (0/1/2/3/4+/—, un toque; 0 equivale a fallo) o, debajo de la card, la fila `Fallo` + `RM` + `Borrar` y los chips de RIR. Arriba de PESO/REPS aparece la **sugerencia de progresión** ("Sugerencia: 62,5 kg × 8 · RIR 2") con `Usar` y descarte. Timer de descanso, RM manual, calculadora de discos y sustitución de ejercicio por máquina ocupada.
- **Orden de sesión (nuevo)**: carrusel de pasados/actual/siguientes con el **tiempo del ejercicio actual** y una card "+" para agregar ejercicio; el orden real se guarda con `completedAt`.
- **Fin de sesión (nuevo)**: resumen con volumen, series y equivalencia divertida ("levantaste el equivalente a ...").
- **Sobrecarga progresiva asistida (v6)**: doble progresión por ejercicio; la sesión siguiente precarga lo hecho y muestra "Sugerencia: 62,5 kg × 8 · RIR 2" con `Usar`.
- **Calentamiento automático por % (v6)**: rampa 45/70/85 % (compuestos) o 55 % (aislados) al iniciar la sesión, redondeada al escalón del equipo, si no hay calentamientos recordados.
- **Backup (v6)**: exportar/importar toda la base en JSON versionado desde Ajustes, con confirmación destructiva.
- **Historial**: sesiones expandibles, volumen por músculo, PRs, gráficos por ejercicio con selección múltiple.
- **Ejercicios**: búsqueda ES/EN, filtro por músculo, GIF, detalle con gráfico de progreso, alta de ejercicios propios.
- **Rutinas**: creación guiada por músculo y preset de orden, creación/borrado, gráficos de los ejercicios de una rutina.
- **Grupos y agenda**: split semanal, días de apertura, overrides.
- **Objetivos y notas**: objetivos por ejercicio/rutina y notas de sesión.
- **Ajustes**: idioma, toggles de entrenamiento (auto-avance, memoria de calentamientos, sugerencias de progresión, calentamiento por %), equipamiento (peso de barra y escalones), backup (exportar/importar), días del gym y simulador de días.

## 6. Reglas de dominio importantes

- **Volumen** = `peso * reps` de series de trabajo completadas (`VolumeCalculator` / `WorkoutMath.totalVolumeKg`).
- **1RM Epley** = `peso * (1 + reps/30)`; si hay RM manual, manda el manual.
- **PREV** = última sesión finalizada que contenga ese ejercicio (no la última de la rutina).
- **Comparación de sesión** = contra la última sesión finalizada de la misma rutina; detecta ausente, distinto orden y sustitución.
- **Orden real** de ejercicios = los completados primero, ordenados por `completedAt` mínimo; el resto, por orden de creación de sus series (que sigue el `sortOrder` de la rutina).
- **Descanso** = `routine_exercises.restSeconds` si existe; si no, 90 s. Solo se inicia al completar series **de trabajo** (no calentamiento ni aproximación).
- **Calentamiento** = grupo aparte: no cuenta para el total de series efectivas configurado en la rutina y el check no dispara descanso.
- **Series planificadas al iniciar** = `max(defaultSets, series efectivas de la última sesión con ese ejercicio)` para las efectivas + `max(warmupSets de la rutina, calentamientos de la última sesión)` para los calentamientos si `rememberWarmupSets` está ON (si está OFF: solo `warmupSets` de la rutina). Las series de calentamiento se prellenan con los valores de la última sesión, matcheando por grupo (calentamiento con calentamiento, efectiva con efectiva).
- **Auto-avance** = al tocar OK la serie se completa y el foco pasa a la siguiente serie no completada (o al siguiente ejercicio); si `autoAdvanceOnComplete` está OFF, el foco se queda en la serie.
- **RIR** = chips 0/1/2/3/4+/— (1 toque); `—` = sin dato. 0 equivale a fallo (`WorkoutMath.withRir` mantiene `reachedFailure` sincronizado).
- **Progresión (v6)** = `domain/ProgressionEngine.kt` (puro): objetivo cumplido -> +1 rep; tope del rango -> +escalón y vuelve al piso; no cumplió -> mantiene; fallo de piso 2 sesiones seguidas -> −5 %; incremento > 10 % de la carga -> puente de +1 rep; chip "4+" en todas + objetivo cumplido -> +escalón. El RIR declarado sólo restringe si supera `rirTarget + 1`. `exercise_prescriptions` guarda el target vigente y `failedFloorLastSession`.
- **Calentamiento automático (v6)** = `domain/WarmupPlanner.kt`: compuestos 45 % x8 / 70 % x5 / 85 % x3; aislados 55 % x8; redondeo al escalón, piso = barra vacía (o escalón), dedupe por peso, máximo 3 y sólo para el primer ejercicio de cada `slot`. Se genera al iniciar la rutina y sólo si no hay calentamientos recordados.
- **Redondeo de carga** = `ProgressionEngine.roundWeight`: barra desde el peso de barra en múltiplos del escalón; el resto en múltiplos del escalón; nunca por debajo del mínimo del equipo.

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

Ideas sueltas todavía sin paquete: superseries, drop sets/rest-pause, ejercicios a peso corporal en volumen/gráficos, notas por serie/ejercicio, importar historial de Hevy (CSV), unidades lb, mediciones corporales y fotos, sincronización opcional.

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
- [x] Calentamiento separado: al marcar una serie como calentamiento pasa a `Calent. 1 de 1` / `Calent. 2 de 2`, no cuenta en el header (sigue 1 serie efectiva) y el OK no inicia descanso.
- [x] Memoria de calentamientos: tras terminar una sesión con 2 calentamientos, el mismo ejercicio arranca con `Calent. 1 de 2` y `Calent. 2` (prellenados con los valores de la última sesión) y después `Serie 1 de 3`.
- [x] Recuerdo OFF: la rutina arranca solo con series efectivas (`Serie 1 de 4`, sin calentamientos).
- [x] Configuración manual en el builder: steppers 3 series + 2 calentamientos se guardan y el entreno los respeta aun con el recuerdo OFF.
- [x] RIR: arranca en 10; 10 taps abajo llegan a 0 y activan `Fallo ✓`; subir a 1 desactiva fallo.
- [x] `+ Serie` en la última serie agrega una efectiva (`Serie 4 de 4`) y el foco salta a ella.
- [x] Al completar todas las series del ejercicio el foco pasa al siguiente y el carrusel marca `3/3`.
- [x] Migración **4→5** real: se instaló el APK v4, se completó onboarding + 1 sesión (1 efectiva + 1 calentamiento), se instaló v5 encima y abrió sin crash conservando datos (onboarding, historial, 600 kg, calentamiento y oportunidad de recordar calentamientos).
- [x] Base migrada verificada con `tools/e2e/check_migration.py`: `user_version=5`, columnas nuevas presentes, toggles en 1, rutinas viejas con `warmupSets=0`, series y volumen intactos.
- [x] Regresión visual: Home, Historial/gráficos, detalle de ejercicio con PR y gráfico, Grupos y Agenda, Objetivos y Notas, Ajustes.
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
