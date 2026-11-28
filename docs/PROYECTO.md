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
| Room | KSP, DB version **4** |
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

## 4. Modelo de datos (Room v4)

| Tabla | Rol |
| --- | --- |
| `exercises` | catálogo (ES/EN, músculos primarios/secundarios, GIF, alternativas) |
| `routines` / `routine_exercises` | rutina y su orden (`sortOrder`), series objetivo, descanso, RIR objetivo |
| `workouts` | sesión; activa si `finishedAt IS NULL` |
| `workout_sets` | serie: peso, reps, tipo (trabajo/calentamiento/aproximación), fallo, RIR, RM manual, `replacedFromExerciseId`, **`completedAt` (nuevo)** |
| `user_preferences` | idioma, onboarding, días de gimnasio, grupo activo, offset de debug |
| `routine_groups` / `routine_group_slots` | split semanal por día |
| `day_overrides` | descanso manual, gimnasio cerrado, rutina forzada |
| `session_notes` | notas etiquetadas por día/sesión |
| `goals` | objetivos por ejercicio o rutina |

Migraciones: `2->3` (enriquecimiento) y `3->4` (agrega `completedAt` a `workout_sets`).
Nunca editar una migración publicada: agregar una nueva y subir `version`.

## 5. Funcionalidades actuales

- **Home**: rutina sugerida según agenda, grupos semanales, estado (al día / recuperable / descanso), inicio de rutina o entreno libre.
- **Sesión activa**: card enfocada con **una serie por vez** (SERIE x de N, DESCANSO y x-1 a la izquierda; PESO y REPS grandes al centro con "serie ant" y "sesión ant"; x+1 a la derecha), check para completar, timer de descanso, tipo de serie, fallo, RIR, RM manual, calculadora de discos, sustitución de ejercicio por máquina ocupada.
- **Orden de sesión (nuevo)**: carrusel de pasados/actual/siguientes con el **tiempo del ejercicio actual** y una card "+" para agregar ejercicio; el orden real se guarda con `completedAt`.
- **Fin de sesión (nuevo)**: resumen con volumen, series y equivalencia divertida ("levantaste el equivalente a ...").
- **Historial**: sesiones expandibles, volumen por músculo, PRs, gráficos por ejercicio con selección múltiple.
- **Ejercicios**: búsqueda ES/EN, filtro por músculo, GIF, detalle con gráfico de progreso, alta de ejercicios propios.
- **Rutinas**: creación guiada por músculo y preset de orden, creación/borrado, gráficos de los ejercicios de una rutina.
- **Grupos y agenda**: split semanal, días de apertura, overrides.
- **Objetivos y notas**: objetivos por ejercicio/rutina y notas de sesión.
- **Ajustes**: idioma, semana de debug, reset.

## 6. Reglas de dominio importantes

- **Volumen** = `peso * reps` de series de trabajo completadas (`VolumeCalculator` / `WorkoutMath.totalVolumeKg`).
- **1RM Epley** = `peso * (1 + reps/30)`; si hay RM manual, manda el manual.
- **PREV** = última sesión finalizada que contenga ese ejercicio (no la última de la rutina).
- **Comparación de sesión** = contra la última sesión finalizada de la misma rutina; detecta ausente, distinto orden y sustitución.
- **Orden real** de ejercicios = los completados primero, ordenados por `completedAt` mínimo; el resto, por orden de creación de sus series (que sigue el `sortOrder` de la rutina).
- **Descanso** = `routine_exercises.restSeconds` si existe; si no, 90 s.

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

## 8. Backlog / ideas (no implementadas)

Ordenadas por relación valor/costo:

1. **Superseries** (dos ejercicios como bloque, descanso al final del bloque).
2. **Series drop set / rest-pause** (hoy hay trabajo, calentamiento y aproximación).
3. **Ejercicios a peso corporal** en gráficos y volumen (hoy `weightKg > 0` los excluye).
4. **Notas por serie** y por ejercicio (hoy solo por sesión).
5. **Plantillas de calentamiento automáticas** según peso objetivo.
6. **Recordatorio de progresión**: "la última vez hiciste 8 reps, probá 82.5 kg".
7. **Export/import JSON** de la base (backup real, hoy no hay).
8. **Importar historial de Hevy** (CSV) para no arrancar de cero.
9. **RPE además de RIR** (es la misma escala invertida; evitar duplicar).
10. **Widget / notificación** con timer de descanso y próxima serie.
11. **Unidades lb** (hoy todo en kg).
12. **Mediciones corporales y fotos** de progreso.
13. **Sincronización opcional** (requiere backend; no prioritario para un MVP offline).

## 9. Entorno de pruebas

### Emulador (liviano, para agentes)

> Instalación paso a paso, configuración del AVD y troubleshooting: [`docs/EMULADOR.md`](EMULADOR.md).

Se usa el **Android CLI** oficial (`cmdline-tools/latest/bin/android.exe`), con comandos pensados para agentes: `emulator`, `run`, `install`, `input`, `layout`, `screen`.

AVD activo: **`gym_default`** — imagen `system-images;android-33;default;x86_64` (AOSP sin Google, 1792 MB RAM, 2 vCPU, 1080×2400). Renderiza y permite `screencap`.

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
