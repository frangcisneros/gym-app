# Roadmap GymApp — investigación aplicada y próximos pasos

> Generado el 2026-11-28 con la iteración de sesión por serie, calentamientos y RIR.
> Basado en tres investigaciones paralelas con fuentes verificadas:
>
> - docs/research/01-apps-competencia.md — 13 apps consolidadas (Play/App Store), qué copiar y qué no.
> - docs/research/02-ciencia-sobrecarga.md — proximidad al fallo, doble progresión, volumen, deload, descanso (PubMed).
> - docs/research/03-ciencia-programacion.md — frecuencia, patrones/ángulos, día perdido, calentamiento (PubMed).
>
> Regla del documento: primero comodidad y automatización con evidencia; nada de "IA coach". Cada paquete (WP) trae un prompt listo para pegar en un agente.

## 0. Revisión 2026-11-28 (post-review): correcciones aplicadas

Se revisaron los pseudocódigos y la coherencia entre documentos. Aplicado:

1. 02 R2: la doble progresión ahora tiene **3 estados** (tope del rango -> subir peso; objetivo cumplido -> +1 rep; no cumplió -> mantener). Ya no sube peso al cumplir el mínimo ni sube el objetivo cuando no cumplió.
2. 02 R2: el criterio de RIR compara contra targetRir + 1 (no un "RIR >= 2" hardcodeado) y el fallo de piso recién baja carga a las **2 sesiones consecutivas** (coherente con 02 §6).
3. 02 R3 / 03 R7: el deload exige **2+ criterios** y mantiene la carga (−50 % series, RIR 3). El estancamiento local de un ejercicio lo resuelve R2, no un deload global.
4. 02 R4: guarda de Epley: con reps + rir <= 1 el 1RM es el peso levantado (antes daba 103,3 kg para 1 rep a 100 kg).
5. 02 §2: se verificó que **no existe un MA que cuantifique sesgo direccional de RIR** (la cita de Halperin es una revisión metodológica de 2020, no un MA); queda [SV] y la app no puede asumir que el usuario subestima reps en reserva.
6. 03 R1: unilateral ya no está hardcodeado en false; unilateral y bilateral van a buckets distintos.
7. 03 R2: el "slot faltante" **sólo alerta si hay redundancia real**; dorsal ya no exige SH_EXT (el tirón vertical lo cubre) y gemelo no exige variante sentada. Sin redundancia, panel informativo pasivo.
8. 03 R3: la alerta FALTANTE ahora llena el grupo de ejercicios, así el "reemplazaA" no queda vacío.
9. 03 R5: la opción C ya no anula su propio tope (topePorSesion = 0,25 y destino = próximas sesiones de ese músculo).
10. 03 R6: rampa con **piso de peso del equipo** y **deduplicación** de pesos tras redondear (con 30 kg en banca no inventa 13,5 kg).
11. Roadmap: WP9 (backup) pasa a Iteración A; WP11 se parte en **WP11a** (datos mínimos para A/B) y **WP11b** (metadatos finos); WP3 Opción A se acota; WP8 separa conteo directo vs fraccional y distingue deload local/sistémico; se agrega la configuración de equipamiento/escalones a WP1; los prompts ya no hardcodean versiones de migración.

**Hallazgo sobre el catálogo (achica WP11):** ExerciseEntity ya tiene equipmentEn/Es (Barbell, Dumbbell, Cable, Machine, Bodyweight), movementPattern (COMPOUND/ISOLATION), primaryMuscles, secondaryMuscles y alternativeSlugs. Para WP1 y WP2 alcanza con agregar el slot y normalizar equipo; no hace falta duplicar compuesto/aislado ni equipo.

## 1. Principios

1. Offline-first: todo se calcula con la base local; sin backend, cuentas ni telemetría.
2. El usuario decide: toda recomendación se muestra como sugerencia con aceptar/descartar; nunca se reescribe una rutina o una serie en silencio.
3. Evidencia o nada: cada regla automática cita su fuente. Si no hay evidencia se marca [SV] (sentido común) o [X] (extrapolación) y queda configurable.
4. 1 toque: RIR, fallo, calentamiento y tipo de serie se resuelven con un tap o un chip. El RIR se elige con chips (0 / 1 / 2 / 3 / 4+ / no sé), no con flechas ni defaults silenciosos.
5. El dato es del usuario: export/import real antes de agregar inteligencia (por eso WP9 es Iteración A).
6. Terminado = compila + tests de dominio + suite UI JVM (`gate.sh jvm`; device/emulador sólo para lo que Robolectric no simula) + docs actualizadas (PROYECTO.md y este archivo).

## 2. Ya implementado (base para lo que sigue)

| Hecho | Dónde |
| --- | --- |
| Sesión serie por serie, orden real, comparación con sesión anterior, PREV | ui/WorkoutScreen.kt, ui/GymViewModel.kt, domain/SessionComparison.kt |
| Pills Serie X de Y, navegación por nombre, OK con auto-avance configurable | ui/WorkoutScreen.kt, domain/WorkoutMath.setPositionLabel |
| Calentamiento como grupo aparte y memoria semana a semana configurable | domain/WorkoutMath.plannedSetCounts, data/Entities.kt (v5) |
| Fallo + RIR con chips (0/1/2/3/4+/—) | ui/WorkoutScreen.kt |
| Backup JSON versionado con export/import por SAF (WP9) | data/BackupRepository.kt, data/BackupCodec.kt, Ajustes |
| Catálogo con slot de patrón/ángulo y equipamiento configurable (WP11a) | data/SeedCatalog.kt, data/Entities.kt, Ajustes |
| Sobrecarga progresiva asistida: doble progresión, sugerencia con Usar, precarga (WP1) | domain/ProgressionEngine.kt, ui/WorkoutScreen.kt, ui/GymViewModel.kt |
| Calentamiento automático por % del peso de trabajo (WP2) | domain/WarmupPlanner.kt, ui/GymViewModel.kt |
| Día perdido con 3 planes de recuperación (WP3) | domain/MissedDayPlanner.kt, ui/MainPanelScreen.kt |
| Memoria del orden real (WP4) | domain/OrderMemory.kt, ui/GymApp.kt |
| Sustitutos por defecto (WP5) | domain/SubstitutionMemory.kt, data/Entities.kt, ui/WorkoutScreen.kt |
| Cobertura de rutina (WP6) | domain/PatternCoverage.kt, ui/RoutineBuilderScreen.kt |
| Récords y festejos (WP7) | ui/HistoryScreen.kt, ui/GoalsAndSettingsScreens.kt |
| Volumen semanal y descarga (WP8) | domain/WeeklyVolumeAdvisor.kt, ui/MainPanelScreen.kt |
| Sesión corta (WP12) | domain/ShortSessionPlanner.kt, ui/WorkoutScreen.kt |
| Notificación de descanso (WP10) | ui/RestTimerNotifications.kt, ui/WorkoutScreen.kt |
| Gestión de rutinas y semanas de 3/4/5 días (WP13) | ui/RoutinesScreen.kt, ui/RoutineBuilderScreen.kt, ui/RoutineGroupsScreen.kt |
| Dos apps prod/dev + datos demo bajo demanda (WP14) | app/build.gradle.kts, GymApplication.kt, data/DevDemoSeeder.kt, GoalsAndSettingsScreens.kt |
| Entreno libre → rutina + descanso a pantalla completa (WP15) | ui/GymApp.kt, ui/GymViewModel.kt, ui/WorkoutScreen.kt |
| Dropset: agrupación por `dropGroupId`, volumen propio sin serie efectiva extra, sin PR ni cierre de ronda (WP16) | data/Entities.kt, domain/VolumeCalculator.kt, domain/PrDetector.kt, domain/GoalEvaluator.kt, domain/SupersetEngine.kt, domain/SessionComparison.kt |
| Volumen, PRs, 1RM Epley, equivalencias divertidas, gráficos | domain/ |
| Agenda adaptativa (días abiertos, overrides, déficit) | domain/AdaptiveScheduler.kt |
| Sustitución de ejercicios por músculo/alternativas | domain/AlternativeExerciseEngine.kt |

## 3. Prioridades

| # | Paquete | Valor | Costo | Prioridad |
| --- | --- | --- | --- | --- |
| WP9 | Export/import JSON + backup local | Alto (riesgo de datos) | S/M | P1 |
| WP11a | Catálogo mínimo: slot + equipo normalizado + peso de barra | Habilitador | S | P1 |
| WP1 | Sobrecarga progresiva asistida (doble progresión + RIR chips + equipo) | Muy alto | M | P1 |
| WP2 | Calentamiento automático por % (con piso de equipo) | Alto | S | P1 |
| WP3 | Día perdido: preguntar y proponer 3 opciones (A acotada) | Muy alto | M | P1 |
| WP4 | Memoria del orden real + "¿guardar este orden?" | Alto | S/M | P2 |
| WP12 | Modo sesión corta (30 min) | Medio | S/M | P2 |
| WP5 | Sustitutos por defecto (aprender de reemplazos repetidos) | Alto | M | P2 |
| WP6 | Cobertura de patrones/ángulos (sólo con redundancia) | Medio | M | P2 |
| WP11b | Catálogo fino: plano, longitud, unilateral, perfil, contraindicaciones | Habilitador | M | P2 |
| WP16 | Dropset en sesión (dominio listo; alta desde la card pendiente) | Medio | S/M | P3 |
| WP7 | Récords con festejo configurable | Medio | S | P3 |
| WP8 | Volumen semanal (conteo directo/fraccional) + deload | Medio | M | P3 |
| WP10 | Timer de descanso en notificación | Medio | M | P3 |

## 4. Paquetes de trabajo

### WP9 — Export/import JSON + backup (va primero)

**Estado: implementado 2026-11-28** (dominio + UI + E2E, 12 tests de codec).

Por qué: hoy no hay backup; un reset o cambio de teléfono = pérdida total. Cada iteración agrega migraciones, así que el backup tiene que existir antes.

UX/datos: Ajustes -> "Exportar datos": JSON con schemaVersion (todas las tablas) en Downloads/GymApp vía Storage Access Framework (ACTION_CREATE_DOCUMENT; sin permisos de almacenamiento). "Importar": ACTION_OPEN_DOCUMENT, valida versión y reemplaza la base en una transacción con confirmación destructiva. El import debe tolerar campos faltantes (los defaults de Room cubren tablas viejas) y rechazar una schemaVersion futura sin tocar datos.

Archivos: data/BackupRepository.kt, ui/GoalsAndSettingsScreens.kt, data/GymDao.kt.

Aceptación: exportar e importar en instalación limpia restaura todas las tablas; archivo corrupto o versión futura -> error claro sin tocar datos; test de round-trip; E2E.

Prompt:
    En gym-app implementá WP9 del ROADMAP: export/import JSON. Leé docs/ROADMAP.md (WP9) y docs/PROYECTO.md (modelo de datos). Agregá data/BackupRepository.kt con export/import versionado (schemaVersion) usando Storage Access Framework (ACTION_CREATE_DOCUMENT / ACTION_OPEN_DOCUMENT, sin permisos de almacenamiento). Serializá todas las tablas Room con org.json o kotlinx.serialization (sin librerías pesadas nuevas). El import debe tolerar campos faltantes (defaults de Room) y rechazar una schemaVersion futura sin tocar datos. UI en Ajustes con confirmación destructiva al importar. Test de round-trip (exportar -> importar -> mismos datos) + E2E + docs.

### WP11a — Catálogo mínimo (slot + equipo)

**Estado: implementado 2026-11-28** (32/32 ejercicios con slot, seed backfill en upgrades; incrementos por equipo salieron como preferencias en WP1).

Por qué: WP1 y WP2 necesitan saber patrón y equipo. Ya existe movementPattern (COMPOUND/ISOLATION) y equipment como texto; falta el slot (patrón/ángulo) y un peso de barra/escalón por equipo.

Qué hacer: agregar a ExerciseEntity el campo slot (enum: PUSH_H, PUSH_H_INC, PUSH_V, PULL_V, PULL_H, SH_EXT, SH_ABD, SH_HABD, ELBOW_FLEX_SUP, ELBOW_FLEX_NEU, ELBOW_EXT_OVER, ELBOW_EXT_PUSH, KNEE_PUSH, KNEE_EXT, HIP_HINGE, HIP_EXT, KNEE_FLEX, PLANTARFLEX, CORE_EXT, CORE_FLEX, CORE_ROT) y completarlo en el seed para los 32 ejercicios. Sumar barWeightKg (default 20 para barra, 0 para el resto) y una constante de escalones por equipo (barra 2,5 kg; mancuernas 2-2,5 kg; máquina/polea 2,5-5 kg). Los ejercicios custom eligen slot con un picker. Migración aditiva, sin tocar datos.

Aceptación: los 32 ejercicios tienen slot válido; el detalle muestra "Cubre: empuje horizontal de pecho"; tests del seed; no rompe alternativas ni ordenamiento.

Prompt:
    En gym-app implementá WP11a del ROADMAP: catálogo mínimo. Leé la tabla patrón->músculos->ejercicios de docs/research/03-ciencia-programacion.md (sección "Tabla: patrón de movimiento") y data/SeedCatalog.kt. Agregá a ExerciseEntity el campo slot (enum con los slots de la tabla) y barWeightKg, y completá el seed para los 32 ejercicios usando equipment y movementPattern que ya existen. Agregá una constante de incremento por equipo y permití elegir slot en ejercicios custom. Migración Room aditiva (incrementá la versión actual, no fijes número). Mostralo en el detalle del ejercicio. Tests del seed (todos con slot) + E2E + docs.

### WP1 — Sobrecarga progresiva asistida

**Estado: implementado 2026-11-28** (ProgressionEngine 18 tests, chips de RIR, banner Usar, equipamiento en Ajustes, prescripción persistida).

Por qué: es la automatización de mayor impacto y hoy no existe. "Reps primero, después peso" es la aplicación razonada de que 5-30 reps son equivalentes para hipertrofia (Schoenfeld 2021) [X]; no hay ECAs de doble progresión. Reglas corregidas en docs/research/02-ciencia-sobrecarga.md R2/R4.

UX (todo configurable, default ON):
1. **RIR con chips** (0 / 1 / 2 / 3 / 4+ / no sé) en la fila de acciones, un toque; reemplazan las flechas actuales. "No sé" no bloquea nada.
2. Tarjeta de sugerencia sobre PESO/REPS al abrir el ejercicio: "62,5 kg x 8 (RIR 2)" con Usar / x. Sólo si el usuario no cargó la serie a mano.
3. Al cerrar el ejercicio se guarda la prescripción de la próxima vez con **tres estados**:
   - todas las series en el tope del rango (12) y RIR <= targetRir + 1 -> subir peso (escalón del equipo) y volver al piso (8);
   - todas >= objetivo y < tope -> objetivo + 1 rep, mismo peso;
   - no llegó al objetivo -> **mantener** (no bajar ni subir);
   - fallo de piso 2 sesiones seguidas -> -5 % sólo en ese ejercicio;
   - "4+" en todas las series + objetivo cumplido -> subir un escalón (señal explícita, no default).
4. **Configuración de equipo** (resuelve "inventario/redondeo" de 01): en Ajustes, peso de barra (20 por defecto) y escalón por equipo; override por ejercicio si hace falta. Toda sugerencia se redondea a un peso que exista.
5. Incrementos default: barra 2,5 kg; mancuernas 2-2,5 kg; máquina/polea 2,5-5 kg; peso corporal 0.
6. Toggle "Sugerencias de progresión" (default ON).

Datos: tabla exercise_prescriptions (exerciseId, routineId?, targetRepsMin, targetRepsMax, targetRir, targetWeightKg, updatedAt). Migración aditiva (incrementar la versión actual de GymDatabase; no hardcodear número).

Aceptación: 3x8 a RIR 2 con objetivo 8/12 -> objetivo 9, mismo peso; 3x12 -> +2,5 kg y objetivo 8; 3x10 a RIR 1 con objetivo 10 -> objetivo 11; 2 sesiones seguidas bajo el piso -> -5 %; "4+" en todas -> +escalón; sin historial -> nada; toggle OFF -> nada. Mínimo 8 tests de la tabla de decisión + E2E.

Prompt:
    En gym-app implementá WP1 del ROADMAP: sobrecarga progresiva asistida. Leé docs/ROADMAP.md (WP1) y docs/research/02-ciencia-sobrecarga.md (secciones 2, 3, R2, R4 y defaults). Antes de codear la regla verificá los tres estados y que el criterio de RIR sea contra targetRir + 1 (está corregido en el doc; no uses "RIR >= 2" hardcodeado). Creá domain/ProgressionEngine.kt puro (sin Android) con la doble progresión y tests JUnit (8+ casos: subir reps, subir peso en tope, mantener al no cumplir, -5% tras 2 fallos de piso, chip 4+, sin historial, redondeo por equipo, sin RIR declarado). Reemplazá las flechas de RIR por chips (0/1/2/3/4+/no sé). Agregá la tabla exercise_prescriptions con migración aditiva (incrementá la versión actual de GymDatabase, no fijes número) y la tarjeta de sugerencia con Usar/x. Configuración de barra/escalones en Ajustes con peso de barra default 20. Textos ES/EN. Al terminar: gradlew testDebugUnitTest assembleDebug, E2E en el emulador (docs/EMULADOR.md, AVD medium_phone) y actualizá docs/PROYECTO.md y ROADMAP.

### WP2 — Calentamiento automático por %

**Estado: implementado 2026-11-28** con una desviación documentada: la rampa se genera al iniciar la sesión (no hay pill), porque las series se ordenan por id; el usuario puede borrar series con `Borrar`.

Por qué: completa la memoria de calentamientos. La rampa hasta ~80-85 % del peso de trabajo mejora rendimiento (Viveiros 2024); el % exacto no está validado [SV]. Depende de WP11a (slot/equipo/barra).

UX: si el ejercicio tiene serie efectiva con peso y no tiene calentamientos recordados, un pill "Calentamiento auto" crea la rampa: compuestos 45 % x 8, 70 % x 5, 85 % x 3; aislados 55 % x 8. Reglas obligatorias: no generar pesos por debajo del piso del equipo (barra vacía / mancuerna más liviana), deduplicar después de redondear y **no repetir la rampa en el segundo compuesto del mismo patrón** en la misma sesión (ya calentó ese patrón). Setting "Generar calentamientos por porcentaje" (default ON); sólo propone, no crea nada sin tocar. El volumen efectivo no cambia.

Aceptación: 100 kg -> 45x8, 70x5, 85x3; 30 kg en banca con escalón 2,5 -> 20x8 y 25x3 (nunca pesos inexistentes); aislado -> una sola; segundo compuesto del mismo patrón -> ninguna; toggle OFF -> no propone.

Prompt:
    En gym-app implementá WP2 del ROADMAP: calentamiento automático por %. Leé docs/ROADMAP.md (WP2) y docs/research/03-ciencia-programacion.md (R6 corregida). Creá domain/WarmupPlanner.kt puro y testeado con: compuestos 45/70/85 % y aislados 55 %, piso de peso del equipo (barra vacía), deduplicación tras redondear y yaCalentoPatron para no repetir compuesto del mismo patrón. UI: pill "Calentamiento auto" que inserta series SetType.WARMUP desde el peso de la primera serie efectiva; setting en Ajustes (default ON). No cuenta como efectivas ni volumen. Tests (30 kg banca, 100 kg, aislado, patrón repetido) + E2E + docs.

### WP3 — Día perdido: preguntar y proponer

**Estado: implementado 2026-11-28** (planner 12 tests, diálogo de dos pasos en Home, opciones A/B/C, DayOverride).

Por qué: hoy el scheduler detecta déficit pero no pregunta si el usuario no fue o se olvidó de cargar. Frecuencia 2x/semana y full body vs split con volumen equiparado (Schoenfeld 2016/2019; Ramos-Campo 2024). Topes +50 % series/sesión y +2 por músculo son heurísticas [X].

UX:
1. Si hay sesión vencida, al abrir Home: "Ayer tocaba Pull Day, ¿no fuiste o te olvidaste de cargarlo?" con No fui / Me olvidé (lo hago ahora) / Ya lo hice (marcar).
2. "Me olvidé" abre la rutina pendiente; "Ya lo hice" crea la sesión retroactiva lógica.
3. "No fui" ofrece 3 opciones con recomendación y costo en una línea:
   - A (acotada, para no reescribir rutinas): **inyectar 1-2 compuestos clave de la rutina perdida en las sesiones abiertas compatibles**, respetando >=48 h y sin superar +50 % de series; NO convertir todo a full body.
   - B: full body corto ese día (3-5 compuestos, RIR 2-3, ~30 min, reusa el planner de WP12).
   - C: frecuencia 1 con más volumen: no reasigna; +1/+2 series por músculo afectado en las próximas sesiones de ese músculo (mismo criterio que 03 R5 corregida).
4. Guardar la decisión como DayOverride para no repetir la pregunta; toggle "Preguntar por sesiones salteadas" (default ON).

Aceptación: día perdido con 2 días abiertos -> 3 opciones y recomienda A; sin días -> C; "me olvidé" limpia el déficit; no repite la pregunta el mismo día; A no toca la rutina guardada; 4 escenarios de test + E2E.

Prompt:
    En gym-app implementá WP3 del ROADMAP: flujo de día perdido. Leé docs/ROADMAP.md (WP3), docs/research/03-ciencia-programacion.md (secciones 2, 5, 8 y R5 corregida) y domain/AdaptiveScheduler.kt. Creá domain/MissedDayPlanner.kt puro con las 3 opciones (A: inyectar 1-2 compuestos clave de la rutina perdida en sesiones abiertas compatibles con >=48 h y +50 % máximo de series; B: full body corto reusando el planner de sesión corta; C: +1/+2 series por músculo afectado en las próximas sesiones de ese músculo). Nunca reescribe la rutina guardada. UI: diálogo en Home con la pregunta no fui / me olvidé / ya lo hice y las 3 acciones; persistí DayOverride. Toggle en Ajustes. Tests con 4 escenarios + E2E + docs.

### WP4 — Memoria del orden real

**Estado: implementado 2026-11-28** (OrderMemory 12 tests, diálogo al finalizar, silencio 28 días).

Por qué: el orden real ya se guarda (completedAt); recordarlo es barato y de alto impacto diario (doc 01).

UX: si en las últimas 3 sesiones de una rutina el orden de completado difiere del sortOrder al menos 2 veces con el mismo patrón, al finalizar el entreno: "Cambiaste el orden seguido. ¿Guardar este orden en la rutina?" (Sí / No / Nunca). Sí reescribe sortOrder; No silencia 4 semanas.

Aceptación: tras 2 sesiones alteradas propone una vez; guardar reordena y el siguiente entreno arranca así; No silencia; tests.

Prompt:
    En gym-app implementá WP4 del ROADMAP: memoria del orden. Leé docs/ROADMAP.md (WP4) y domain/SessionComparison.kt. Agregá domain/OrderMemory.kt puro que detecte si el orden real de las últimas 3 sesiones difiere del sortOrder al menos 2 veces con el mismo patrón. Al finalizar el entreno, si aplica, mostrar "¿Guardar este orden en la rutina?" (Sí/No/Nunca); Sí reescribe sortOrder; No/Nunca persiste para no insistir 4 semanas. Tests + E2E + docs.

### WP12 — Modo sesión corta

**Estado: implementado 2026-11-28** (planner 11 tests, botón "Corta" en la lista de rutinas).

Por qué: complementa WP3; "no tengo tiempo" es la causa principal de sesiones salteadas. Con poco tiempo conviene priorizar compuestos (Simão 2012) [X].

UX: opción "Sesión corta (30 min)" al iniciar rutina o al salir a mitad: 3-5 ejercicios (compuestos primero según orden de rutina, sin repetir slot), series ajustadas, tiempo estimado y volumen perdido. Si abandona a mitad: ofrecer "1 serie por patrón pendiente" antes de salir.

Aceptación: 5 ejercicios y 30 min -> 3-4 compuestos sin repetir slot; salir a mitad ofrece cierre rápido; tests + E2E.

Prompt:
    En gym-app implementá WP12 del ROADMAP: modo sesión corta. Leé docs/ROADMAP.md (WP12) y docs/research/03-ciencia-programacion.md (sección 9 y R8). Agregá domain/ShortSessionPlanner.kt puro: dado la rutina y los minutos devuelve 3-5 ejercicios (compuestos primero, sin repetir slot) con series ajustadas y volumen perdido estimado. UI: "Sesión corta (30 min)" al iniciar y al intentar salir de una sesión incompleta ("llevar 1 serie por patrón pendiente"). Tests + E2E + docs.

### WP5 — Sustitutos por defecto

**Estado: implementado 2026-11-28** (tabla de sustituciones, contador y "hacer por defecto" en el diálogo).

Por qué: la app ya sustituye por máquina ocupada. Recordar sustituciones y ofrecer "por defecto" es valorado (doc 01); el ranking fino depende de WP11b.

UX: registrar cada sustitución (quién -> por quién, motivo, fecha, si completó series). En el diálogo mostrar "Usado 3 veces en las últimas 8 sesiones" y "Hacer por defecto" (edita la rutina, no la sesión). Tras la 3ra igual en 90 días, pop-up post-sesión "¿Cambio Press Banca por Press Inclinado en Push Day?".

Aceptación: 3 sustituciones iguales en 90 días -> sugiere una vez; aceptar reemplaza en la rutina conservando historial; No no insiste.

Prompt:
    En gym-app implementá WP5 del ROADMAP: sustitutos por defecto. Leé docs/ROADMAP.md (WP5), docs/research/03-ciencia-programacion.md (R4) y domain/AlternativeExerciseEngine.kt. Agregá tabla exercise_substitutions (migración aditiva, incrementá la versión actual), registro al sustituir y domain/SubstitutionMemory.kt puro que detecte 3 sustituciones iguales en 90 días. En el diálogo de alternativa mostrar el contador y "Hacer por defecto" (edita la rutina); pop-up post-sesión cuando se cumpla la regla. Tests + E2E + docs.

### WP6 — Cobertura de patrones (sólo con redundancia)

**Estado: implementado 2026-11-28** (PatternCoverage 15 tests, panel de cobertura en el builder).

Por qué: pedido explícito ("5 dorsaleras -> sugerime otro ángulo y decime por qué"). La evidencia de hipertrofia regional es limitada; se presenta como sugerencia, no como rutina incompleta. Requiere WP11a/b.

UX: panel "Cobertura" en el builder por músculo primario, con ejercicios por slot. Reglas corregidas (03 R2): el aviso de redundancia salta con >=3 en el mismo bucket; el "slot faltante" sólo se propone si además hay redundancia real (2+ en un mismo bucket), donde cambiar uno mejora cobertura sin sumar volumen; sin redundancia es un panel informativo pasivo, sin alerta. No exigir SH_EXT en dorsal (el tirón vertical lo cubre) ni variante sentada de gemelo. Botón "¿Por qué?" con la cita.

Aceptación: 5 de dorsal -> avisa redundancia y propone un slot faltante con explicación; 2 de dorsal (vertical + horizontal) -> sin alerta; 2 curls iguales -> sugiere reemplazar; tests con catálogo fixture.

Prompt:
    En gym-app implementá WP6 del ROADMAP: cobertura y redundancia. Leé docs/ROADMAP.md (WP6), docs/research/03-ciencia-programacion.md (R1-R3 corregidas) y domain/RoutineOrderer.kt. Agregá domain/PatternCoverage.kt puro con buckets (slot/plano/longitud/unilateral/perfil) y las reglas corregidas: alerta de redundancia con >=3 mismo bucket; slot faltante sólo si hay redundancia real (nunca como "rutina incompleta"); dorsal no exige SH_EXT ni gemelo variante sentada; sin redundancia, panel pasivo. UI: panel "Cobertura" en RoutineBuilderScreen con "¿Por qué?" citando evidencia; sin auto-edición. Tests con catálogo fixture + E2E + docs.

### WP7 — Récords con festejo configurable

**Estado: implementado 2026-11-28** (panel de récords en Historial + toggle de festejos; sin animación avanzada).

Por qué: pedido explícito; la infraestructura ya existe (PrDetector, VolumeFunFacts, banner de PR, resumen).

UX: panel "Récords" en Historial (PR por ejercicio: peso, e1RM, reps, equivalencias y racha semanal). Celebración breve al batir PR. Setting "Festejos y animaciones" (default ON) que apaga la animación sin apagar el dato. Sin sonidos por defecto ni redes.

Aceptación: PR -> banner con equivalencia e ícono; toggle OFF -> banner simple; panel lista actual y anterior; estado vacío claro.

Prompt:
    En gym-app implementá WP7 del ROADMAP: récords y festejo configurable. Leé docs/ROADMAP.md (WP7), domain/PrDetector.kt y domain/VolumeFunFacts.kt. Agregá un panel "Récords" (PR actual y anterior por ejercicio, equivalencias y racha) desde Historial y celebrá PRs con ícono/animación breve. Setting "Festejos y animaciones" (default ON). Sin sonidos por defecto ni redes. Tests de agregación + E2E + capturas + docs.

### WP8 — Volumen semanal y deload

**Estado: implementado 2026-11-28** (advisor 14 tests, panel en Home, deload aplicable a la próxima sesión).

Por qué: VolumeCalculator ya calcula series efectivas. Ojo con la calibración (revisión 2026-11-28): las bandas 8-16 / aviso >20 son sobre series **directas**; con conteo fraccional (directa 1,0 / sinergista 0,5 / estabilizador 0,0) los números suben y en un PPL normal el deltoides anterior supera 20 fácil. Mostrar directas y fraccionales por separado y recién avisar por encima de ~24-25 fraccionales. Deload sistémico: 2+ criterios (ver 02 R3 corregida), −50 % series y misma carga, sólo si hay fatiga sistémica; el estancamiento de un ejercicio lo maneja WP1.

UX: panel por músculo con barras y aviso suave (<6 directas, >20 directas o >24 fraccionales). Tarjeta "¿Semana de descarga?" sólo con 2+ criterios y que aplique a la próxima sesión (o a la semana, configurable). Toggle para silenciar.

Aceptación: 8 directas -> ok; 22 directas -> aviso; conteo fraccional no dispara falsos positivos en PPL; 2 fallos + sin progreso -> propone deload; tests + E2E.

Prompt:
    En gym-app implementá WP8 del ROADMAP: volumen semanal y deload. Leé docs/ROADMAP.md (WP8), docs/research/02-ciencia-sobrecarga.md (R3 corregida, R5 y defaults) y domain/VolumeCalculator.kt. Agregá domain/WeeklyVolumeAdvisor.kt puro: bandas sobre series directas (6-20, aviso <6 y >20) y aviso separado para fraccionales (>24), renombrando el conteo a PRIMARIO 1,0 / SINERGISTA 0,5 / ESTABILIZADOR 0,0. Deload sólo con 2+ criterios, −50 % series y misma carga. UI: panel de volumen por músculo con directas y fraccionales separadas y tarjeta "Semana de descarga" cuando corresponda. Tests (PPL sin falsos positivos) + E2E + docs.

### WP11b — Catálogo fino

**Estado: implementado 2026-11-28** (campos finos en los 32 ejercicios, usados por el panel de cobertura).

Por qué: WP5/WP6 necesitan plano, longitud, unilateral, perfil de resistencia, contraindicaciones y nivel técnico. Es datos, no algoritmo.

Qué hacer: agregar esos campos a ExerciseEntity y completarlos en el seed; mostrarlos en el detalle; migración aditiva.

Aceptación: todos los ejercicios tienen los campos; el ranking de sustitutos y el cierre de WP6 los usan; tests del seed.

Prompt:
    En gym-app implementá WP11b del ROADMAP: catálogo fino. Leé docs/ROADMAP.md (WP11b) y la tabla de slots de docs/research/03-ciencia-programacion.md. Agregá a ExerciseEntity plano, longitud, unilateral, perfil de resistencia, contraindicaciones y nivel técnico; completá el seed para todos los ejercicios; migración aditiva; mostralo en el detalle y usalo en el ranking de sustitutos. Tests del seed + E2E + docs.

### WP13 — Gestión de rutinas y semanas variables

**Estado: implementado 2026-11-28.** Pedido de usuario fuera del roadmap original: pantalla `Rutinas` con editar/vaciar/borrar (conservando el historial de sesiones), builder en modo edición que mantiene el `routineId`, variantes de grupo de 3/4/5 días para semanas con feriado y chips de grupo activo en Home.

### WP14 — Dos apps (principal y desarrollo) con datos demo a demanda

**Estado: implementado 2026-11-29.** Flavors `prod` (`com.gymapp`) y `dev` (`com.gymapp.dev`, "GymApp Dev"), instalables a la vez. Prod arranca limpia (onboarding, catálogo, rutinas reales y grupos) sin nada de debug; dev arranca limpia (sólo catálogo) y tiene en Ajustes el botón **Cargar datos dummies** (rutinas + grupos + 6 semanas de historial) y **Dejar todo limpio**. La prod se actualiza con `adb install -r` conservando datos; la dev se instala siempre limpia con `tools/dev/install_dev_clean.ps1`.

### WP15 — Entreno libre guardable como rutina + descanso a pantalla completa

**Estado: implementado 2026-11-29.** Al finalizar un entreno libre se ofrece guardarlo como rutina con nombre editable (ejercicios en el orden real, series efectivas y calentamientos). En sesión, el descanso reemplaza la card por timer + ±15 s + Saltar y al saltarlo avanza a la serie siguiente; se eliminó el botón de "serie siguiente" (sólo se avanza con OK).

### WP10 — Timer de descanso en notificación

**Estado: implementado 2026-11-28** (notificación con cronómetro y acciones; sin servicio en primer plano).

UX: notificación persistente con cuenta regresiva y acciones -15/+15/Saltar; se cancela al terminar o finalizar la sesión. Permiso POST_NOTIFICATIONS en Android 13+ pedido la primera vez que se completa una serie, con explicación.

Prompt:
    En gym-app implementá WP10 del ROADMAP: timer en notificación. Leé docs/ROADMAP.md (WP10) y ui/GymViewModel.kt (timer actual). Agregá una notificación con chronometer (Foreground Service) que refleje el timer de descanso con acciones -15/+15/Saltar; el estado sigue en el ViewModel y la notificación es sólo una vista. Canal "Timer de descanso" y POST_NOTIFICATIONS pedido sólo la primera vez con explicación. E2E en emulador + docs.

### WP16 - Dropset

**Estado: dominio implementado 2026-12-06; alta desde la card en W7b, con caso E2E listo (`issue_34.py`).** El dropset dejó de ser una idea suelta: `workout_sets` guarda `dropGroupId`/`dropIndex` (migración 11→12) y las reglas de dominio ya tratan al drop como parte de su serie padre. Un drop suma volumen y entra al 1RM, pero `VolumeCalculator` no lo cuenta como serie efectiva extra, `PrDetector` no lo usa para PR ni baseline, `GoalEvaluator` no lo suma a la meta, `SupersetEngine` no lo considera para cerrar ronda y `SessionComparison`/`WorkoutMath` lo excluyen del orden y del conteo planificado. Tests JVM: `Migration11To12Test`, `GoalEvaluatorTest`, `PrDetectorTest`, `SupersetEngineTest`, `SessionComparisonTest`, `WorkoutMathTest.plannedSetCounts_ignoresDropSets`. El E2E de alta vive en `tools/e2e/cases/issue_34.py` (padre 40×10, Drop 1 a 30, Drop 2 a 20, 760 kg y 1 serie efectiva, historial con `Drop`).

## 5. No construir (la investigación lo desaconseja)

- Fallo obligatorio en todas las series o en la última de cada ejercicio: sin ventaja sobre no-fallo (Refalo 2023).
- MEV/MAV/MRV como valores medidos: modelo propietario, no evidencia (Pelland 2026).
- Prescripción por %1RM fijo sin calibración: alta variabilidad individual (Whisenant 2003).
- RIR con decimales; y nada de defaults tipo "RIR 10" que disparen reglas: chips explícitos.
- Readiness/HRV/cuestionarios largos como insumo de carga.
- Deload por calendario fijo, por una sola sesión mala o con un solo criterio.
- Periodización por bloques automática / cambiar de rutina cada X semanas.
- Feed social, AI coach genérico y gamificación pesada (doc 01 §3).

## 6. Fuentes

- Apps: docs/research/01-apps-competencia.md.
- Sobrecarga, RIR, volumen, deload, descanso: docs/research/02-ciencia-sobrecarga.md.
- Frecuencia, ángulos, sustitutos, día perdido, calentamiento: docs/research/03-ciencia-programacion.md.

## 7. Orden de iteraciones (revisado)

| Iteración | Paquetes | Por qué |
| --- | --- | --- |
| A — cimientos + sesión diaria | WP9, WP11a, WP1, WP2 — **implementada 2026-11-28** | Protegés datos antes de migrar, desbloqueás los datos que WP1/WP2 necesitan y arreglás el input de RIR de entrada. |
| B — semana real | WP4, WP12, WP3 — **implementada 2026-11-28** | WP4 es barato y de alto impacto; WP12 ya tiene slot y sirve de bloque para la Opción B de WP3. |
| C — inteligencia de rutina | WP11b, WP5, WP6 — **implementada 2026-11-28** | WP5 tiene más uso real que WP6; WP6 cierra con el catálogo completo. |
| D — feedback y plataforma | WP7, WP8, WP10 — **implementada 2026-11-28** | Retención, monitoreo semanal y comodidad en segundo plano, sin bloquear el core. |

Antes de cada iteración: gradlew testDebugUnitTest assembleDebug, arrancar el AVD medium_phone (docs/EMULADOR.md §11), probar de punta a punta con capturas y actualizar docs/PROYECTO.md.