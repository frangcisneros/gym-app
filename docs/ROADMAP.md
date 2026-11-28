# Roadmap GymApp — investigación aplicada y próximos pasos

> Generado el 2026-11-28 con la iteración de sesión por serie, calentamientos y RIR.
> Basado en tres investigaciones paralelas con fuentes verificadas:
>
> - docs/research/01-apps-competencia.md — 13 apps consolidadas (Play/App Store), qué copiar y qué no.
> - docs/research/02-ciencia-sobrecarga.md — proximidad al fallo, doble progresión, volumen, deload, descanso (PubMed).
> - docs/research/03-ciencia-programacion.md — frecuencia, patrones/ángulos, día perdido, calentamiento (PubMed).
>
> Regla del documento: primero comodidad y automatización con evidencia; nada de "IA coach". Cada paquete (WP) trae un prompt listo para pegar en un agente.

## 1. Principios

1. Offline-first: todo se calcula con la base local; sin backend, cuentas ni telemetría.
2. El usuario decide: toda recomendación se muestra como sugerencia con aceptar/descartar; nunca se reescribe una rutina o una serie en silencio.
3. Evidencia o nada: cada regla automática cita su fuente. Si no hay evidencia se marca [SV] (sentido común) o [X] (extrapolación) y queda configurable.
4. 1 toque: RIR, fallo, calentamiento y tipo de serie se resuelven con un tap.
5. El dato es del usuario: export/import real antes de agregar inteligencia.
6. Terminado = compila + tests de dominio + E2E en emulador con capturas + docs actualizadas (PROYECTO.md y este archivo).

## 2. Ya implementado (base para lo que sigue)

| Hecho | Dónde |
| --- | --- |
| Sesión serie por serie, orden real, comparación con sesión anterior, PREV | ui/WorkoutScreen.kt, ui/GymViewModel.kt, domain/SessionComparison.kt |
| Pills Serie X de Y, navegación por nombre (Serie anterior/siguiente), OK con auto-avance configurable | ui/WorkoutScreen.kt, domain/WorkoutMath.setPositionLabel |
| Calentamiento como grupo aparte (no cuenta como efectiva) y memoria semana a semana configurable | domain/WorkoutMath.plannedSetCounts, data/Entities.kt (v5) |
| Fallo + RIR con flechas (arranca en 10; 0 = fallo) | ui/WorkoutScreen.kt |
| Volumen, PRs, 1RM Epley, equivalencias divertidas, gráficos | domain/ |
| Agenda adaptativa (días abiertos, overrides, déficit) | domain/AdaptiveScheduler.kt |
| Sustitución de ejercicios por músculo/alternativas | domain/AlternativeExerciseEngine.kt |

## 3. Prioridades

| # | Paquete | Valor | Costo | Prioridad |
| --- | --- | --- | --- | --- |
| WP1 | Sobrecarga progresiva asistida (doble progresión + RIR) | Muy alto | M | P1 |
| WP2 | Calentamiento automático por % del peso de trabajo | Alto | S | P1 |
| WP3 | Día perdido: preguntar y proponer 3 opciones | Muy alto | M | P1 |
| WP4 | Memoria del orden real + "¿guardar este orden?" | Alto | S/M | P1 |
| WP5 | Sustitutos por defecto (aprender de reemplazos repetidos) | Alto | M | P2 |
| WP6 | Cobertura de patrones/ángulos + redundancia con fuente | Alto | M | P2 |
| WP7 | Récords con festejo configurable | Medio | S | P2 |
| WP8 | Volumen semanal por músculo + deload sugerido | Medio | M | P2 |
| WP9 | Export/import JSON + backup local | Alto (riesgo) | S/M | P2 |
| WP10 | Timer de descanso en notificación | Medio | M | P3 |
| WP11 | Catálogo enriquecido (patrón/ángulo/equipo/lateralidad) | Habilitador | M | P2 |
| WP12 | Modo sesión corta (30 min) | Medio | S/M | P3 |

## 4. Paquetes de trabajo

### WP1 — Sobrecarga progresiva asistida

Por qué: es la automatización de mayor impacto. "Reps primero, después peso" es la aplicación razonada de que 5-30 reps son equivalentes para hipertrofia (Schoenfeld 2021) y de la sobrecarga explícita [X] (no hay ECA de doble progresión). Umbrales de %1RM según RIR en docs/research/02-ciencia-sobrecarga.md.

UX:
1. Al abrir un ejercicio con historial, tarjeta chica sobre PESO/REPS: "Sugerencia: 62,5 kg x 8 (RIR 2)" con botones Usar / x. Solo si el usuario no cargó nada a mano.
2. Al completar todas las series del ejercicio se calcula y guarda la prescripción de la próxima vez.
3. Regla: logró todas las reps con RIR >= 2 -> +1 rep; llegó al tope del rango (12) -> + incremento de peso y vuelve al piso (8); falló el piso del rango 2 veces -> -5 %; RIR >= 4 en todas -> subir peso; sin RIR -> comparar reps logradas contra el objetivo.
4. Incrementos: barra 2,5 kg; mancuernas 2-2,5 kg; máquina/polea 2,5-5 kg; resto 2,5 % redondeado.
5. Toggle en Ajustes "Sugerencias de progresión" (default ON). Apagado no muestra tarjeta ni aproximación.

Datos: tabla exercise_prescriptions (exerciseId, routineId?, targetRepsMin, targetRepsMax, targetRir, targetWeightKg, incrementKg, updatedAt). Migración v6 aditiva.

Archivos: domain/ProgressionEngine.kt (puro), data/Entities.kt, data/GymDao.kt, data/GymDatabase.kt, ui/GymViewModel.kt, ui/WorkoutScreen.kt, ui/GoalsAndSettingsScreens.kt.

Aceptación: 3x10 a RIR 2 con 60 kg -> próxima 11 reps con 60 (o 62,5 x 8 si ya estaba en 12); 2 fallos consecutivos bajo el piso -> -5 %; sin historial -> nada; toggle OFF -> nada; 8 tests unitarios de la tabla de decisión; E2E con captura.

Prompt:
    En gym-app (Kotlin/Compose/Room; docs/PROYECTO.md describe la arquitectura) implementá WP1 del ROADMAP: sobrecarga progresiva asistida. Leé docs/ROADMAP.md (WP1) y docs/research/02-ciencia-sobrecarga.md (secciones 3, R2, R4 y defaults). Creá domain/ProgressionEngine.kt puro (sin Android) con la regla de doble progresión + RIR y tests JUnit con al menos 8 casos (subir reps, subir peso al tope del rango, fallo de piso, RIR >= 4, sin historial, incrementos por equipo). Agregá la tabla con migración Room v6 (aditiva, sin romper datos) y la tarjeta de sugerencia en WorkoutScreen con Usar/x, más el toggle en Ajustes (default ON). Textos ES/EN. Al terminar: gradlew testDebugUnitTest assembleDebug, prueba el flujo en el emulador (docs/EMULADOR.md, AVD medium_phone) y actualizá docs/PROYECTO.md y ROADMAP. No agregues dependencias.

### WP2 — Calentamiento automático por %

Por qué: completa la memoria de calentamientos ya implementada. La rampa hasta ~80-85 % del peso de trabajo mejora rendimiento (Viveiros 2024); el % exacto no está validado [SV]. Debe poder desactivarse.

UX: si el ejercicio tiene serie efectiva con peso y no tiene calentamientos recordados, un pill "Calentamiento auto" crea 2-3 series: 45 % x 8, 70 % x 5, 85 % x 3 (compuestos) o 55 % x 8 (aislados), redondeando al incremento y omitiendo rampas menores a la barra. Nunca cuenta como volumen (SetType.WARMUP ya se excluye). Setting "Generar calentamientos por porcentaje" (default ON); solo propone, no crea nada sin tocar.

Archivos: domain/WarmupPlanner.kt, ui/WorkoutScreen.kt, data/Entities.kt, migración.

Aceptación: 100 kg -> 45x8, 70x5, 85x3; aislado -> una sola; toggle OFF -> no propone; volumen efectivo sin cambios.

Prompt:
    En gym-app implementá WP2 del ROADMAP: calentamiento automático por %. Leé docs/ROADMAP.md (WP2) y docs/research/03-ciencia-programacion.md (sección 7 y R6). Creá domain/WarmupPlanner.kt puro y testeado (compuestos 45/70/85 %, aislados 55 %, redondeo, omitir rampas bajo la barra). UI: pill "Calentamiento auto" en la card actual que inserta series SetType.WARMUP con los pesos calculados desde la primera serie efectiva; setting en Ajustes (default ON). No contar como efectivas ni volumen. E2E en emulador, capturas y docs.

### WP3 — Día perdido: preguntar y proponer

Por qué: hoy el scheduler detecta déficit pero no pregunta si el usuario no fue o se olvidó de cargar. Frecuencia 2x/semana y full body vs split con volumen equiparado (Schoenfeld 2016/2019; Ramos-Campo 2024); "1x/semana alcanza con volumen equiparado" para el caso sin tiempo. Topes +50 % series/sesión y +2 por músculo son heurísticas de seguridad [X].

UX:
1. Si hay sesión vencida, al abrir Home un diálogo: "Ayer tocaba Pull Day, ¿no fuiste o te olvidaste de cargarlo?" con No fui / Me olvidé de cargar (lo hago ahora) / Ya lo hice, marcar como hecho.
2. "Me olvidé" abre la rutina pendiente.
3. "No fui" ofrece 3 opciones con recomendación y costo en una línea: A) frecuencia 2 con full body repartiendo volumen (+50 % máximo por sesión, +2 series por músculo, nunca dos sesiones del mismo músculo con <48 h); B) full body corto (3-5 compuestos, RIR 2-3, ~30 min); C) frecuencia 1 con más volumen (no reasigna; +1/+2 series por músculo afectado en la próxima sesión).
4. Guardar la decisión como DayOverride (SKIPPED_MISSED o FORCED_ROUTINE) para no repetir la pregunta.
5. Setting "Preguntar por sesiones salteadas" (default ON).

Archivos: domain/MissedDayPlanner.kt, domain/AdaptiveScheduler.kt (exponer días disponibles), ui/MainPanelScreen.kt, ui/GymViewModel.kt, data/Entities.kt.

Aceptación: día perdido con 2 días abiertos -> 3 opciones y recomienda A; sin días -> C; "me olvidé" abre la rutina y limpia el déficit; no repite la pregunta el mismo día; 4 escenarios de test + E2E.

Prompt:
    En gym-app implementá WP3 del ROADMAP: flujo de día perdido. Leé docs/ROADMAP.md (WP3), docs/research/03-ciencia-programacion.md (secciones 2, 5, 8 y R5) y domain/AdaptiveScheduler.kt. Creá domain/MissedDayPlanner.kt puro que devuelva las 3 opciones (A full body frecuencia 2, B full body corto, C frecuencia 1 con volumen extra) con recomendación, supuestos y costo, respetando topes de +50 % series/sesión y +2 por músculo y sin programar el mismo músculo con <48 h. UI: diálogo en Home cuando hay sesión vencida (no fui / me olvidé de cargar / ya lo hice), persistiendo DayOverride para no repetir la pregunta. Toggle en Ajustes (default ON). Tests del planner con 4 escenarios. E2E con capturas y docs.

### WP4 — Memoria del orden real

Por qué: el orden real ya se guarda (completedAt). Recordar el orden y los reemplazos reales es una de las diferencias más valoradas en las apps consolidadas (doc 01), y el dato ya existe: costo bajo.

UX: si en las últimas 3 sesiones de una rutina el orden de completado difiere del sortOrder al menos 2 veces con el mismo patrón, al finalizar el entreno pop-up "Cambiaste el orden seguido. ¿Guardar este orden en la rutina?" (Sí / No / Nunca para esta rutina). Sí reescribe sortOrder; No no vuelve a preguntar por 4 semanas.

Archivos: domain/OrderMemory.kt, ui/GymApp.kt (diálogo), ui/GymViewModel.kt, data/Entities.kt.

Aceptación: tras 2 sesiones con orden alterado propone una vez; guardar reordena y el siguiente entreno arranca así; No silencia 4 semanas; tests.

Prompt:
    En gym-app implementá WP4 del ROADMAP: memoria del orden. Leé docs/ROADMAP.md (WP4) y domain/SessionComparison.kt. Agregá domain/OrderMemory.kt puro que detecte si el orden real de las últimas 3 sesiones de una rutina difiere del sortOrder al menos 2 veces con el mismo patrón. Al finalizar el entreno, si aplica, mostrar diálogo "¿Guardar este orden en la rutina?" (Sí/No/Nunca para esta rutina); Sí reescribe sortOrder; No/Nunca persiste la decisión para no insistir 4 semanas. Tests + E2E + docs.

### WP5 — Sustitutos por defecto

Por qué: la app ya permite sustituir por máquina ocupada. La investigación de apps muestra que recordar sustituciones y ofrecer "hacerlo por defecto" es valorado; el doc 03 (R4) da el ranking y la regla de aprendizaje.

UX: registrar cada sustitución (quién -> por quién, motivo, fecha, si completó series). En el diálogo de alternativa mostrar "Usado 3 veces en las últimas 8 sesiones" y botón "Hacer por defecto" (edita la rutina, no la sesión). Tras la 3ra sustitución igual en 90 días, pop-up post-sesión "¿Cambio Press Banca por Press Inclinado en Push Day?".

Archivos: data/Entities.kt (tabla exercise_substitutions), domain/SubstitutionMemory.kt, ui/WorkoutScreen.kt, ui/GymViewModel.kt.

Aceptación: 3 sustituciones iguales en 90 días -> sugiere una vez; aceptar reemplaza en la rutina y conserva historial; No no insiste.

Prompt:
    En gym-app implementá WP5 del ROADMAP: sustitutos por defecto. Leé docs/ROADMAP.md (WP5), docs/research/03-ciencia-programacion.md (R4) y domain/AlternativeExerciseEngine.kt. Agregá tabla exercise_substitutions (migración v7), registro al sustituir en sesión y domain/SubstitutionMemory.kt puro que detecte 3 sustituciones iguales en 90 días. En el diálogo de alternativa mostrar el contador y "Hacer por defecto" (edita la rutina); pop-up post-sesión cuando se cumpla la regla. Tests + E2E + docs.

### WP6 — Cobertura de patrones y redundancia (con fuente)

Por qué: pedido explícito ("5 dorsaleras distintas -> sugerime otro ángulo y decime por qué"). La evidencia de hipertrofia regional y variación es limitada, así que se presenta como sugerencia de cobertura, nunca como obligación. Requiere los datos del WP11; sin ellos, versión degradada por movementPattern + primaryMuscles.

UX: en el builder de rutinas, panel "Cobertura" por músculo primario con ejercicios por slot/ángulo (empuje/tirón horizontal y vertical, flexión/extensión de hombro y codo, rodilla, cadera, pantorrilla, core). Si hay >=3 en el mismo bucket: aviso "3 ejercicios de dorsal en el mismo patrón; probable redundancia". Si falta un slot esperado y hay >=2 ejercicios del músculo: sugerencia "agregá jalón a brazo recto (cubre extensión de hombro)" con botón "¿Por qué?" que muestra la cita. Nunca auto-edita.

Archivos: domain/PatternCoverage.kt, ui/RoutineBuilderScreen.kt, data/Entities.kt (WP11).

Aceptación: rutina de 5 de dorsal -> avisa redundancia y propone slot faltante con explicación y fuente; no avisa en 2 (compuesto + aislado); tests con catálogo fixture.

Prompt:
    En gym-app implementá WP6 del ROADMAP: cobertura y redundancia de ejercicios. Leé docs/ROADMAP.md (WP6), la tabla patrón->músculos de docs/research/03-ciencia-programacion.md y domain/RoutineOrderer.kt. Agregá al catálogo los campos de patrón/ángulo necesarios (si no están, implementá la versión degradada por movementPattern + primaryMuscles) y domain/PatternCoverage.kt puro con detección de redundancia (>=3 mismo bucket) y slots faltantes. UI: panel "Cobertura" en RoutineBuilderScreen con avisos y "¿Por qué?" citando la evidencia; sin auto-edición. Tests con catálogo fixture + E2E + docs.

### WP7 — Récords con festejo configurable

Por qué: pedido explícito ("levantaste el equivalente a 3 vacas" con íconos y festejo, activable). La infraestructura ya existe (PrDetector, VolumeFunFacts, banner de PR, resumen final): es barato y muy visible.

UX:
1. Panel "Récords" en Historial: PRs por ejercicio (peso, e1RM, reps) con equivalencias de VolumeFunFacts y racha semanal.
2. Celebración al batir PR: animación breve + ícono grande. Setting "Festejos y animaciones" (default ON) que apaga la animación pero no el dato. Sin sonidos fuertes por defecto.
3. Sin compartir en redes (no copiar el feed social).

Archivos: ui/HistoryScreen.kt (o pantalla nueva), ui/GymApp.kt, domain/VolumeFunFacts.kt, data/Entities.kt, ui/WorkoutScreen.kt.

Aceptación: PR nuevo -> banner con equivalencia e ícono; toggle OFF -> banner simple sin animación; panel lista PR actual y anterior; estado vacío claro.

Prompt:
    En gym-app implementá WP7 del ROADMAP: récords y festejo configurable. Leé docs/ROADMAP.md (WP7), domain/PrDetector.kt y domain/VolumeFunFacts.kt. Agregá un panel "Récords" (PR por ejercicio con peso/e1RM/reps, equivalencias divertidas y racha) accesible desde Historial, y celebrá PRs en sesión/resumen con ícono o animación breve. Setting "Festejos y animaciones" (default ON) que apague la animación conservando el dato. Sin sonidos por defecto ni redes. Tests de agregación + E2E con capturas + docs.

### WP8 — Volumen semanal y deload

Por qué: VolumeCalculator ya calcula series efectivas (directas + 0,5 fraccionales). Banda práctica 10-16 series/semana, avisar > 20; disparadores de deload: 2 fallos consecutivos, 3 sesiones sin progreso, RIR <= 1 con reps cayendo. Límites heurísticos [SV]; la dirección (retornos decrecientes) tiene evidencia.

UX: panel en Home/Historial con series efectivas por músculo en la semana vs banda 10-16 (aviso suave <6 y >20). Si se disparan 2+ criterios: tarjeta "¿Semana de descarga?" con "aplicar a la próxima sesión" (50 % series, misma carga, RIR >= 3) que solo precarga una sesión. Setting para silenciar.

Archivos: domain/WeeklyVolumeAdvisor.kt, ui/MainPanelScreen.kt, ui/GymViewModel.kt, data/Entities.kt.

Aceptación: 8 series de pecho -> ok; 22 -> aviso; dos fallos seguidos -> propone deload; aplicar solo modifica la sesión siguiente.

Prompt:
    En gym-app implementá WP8 del ROADMAP: volumen semanal y deload. Leé docs/ROADMAP.md (WP8), docs/research/02-ciencia-sobrecarga.md (secciones 4, R3, R5 y defaults) y domain/VolumeCalculator.kt. Agregá domain/WeeklyVolumeAdvisor.kt puro (banda 10-16, avisos <6 y >20, criterios de deload) con tests. UI: panel de volumen semanal por músculo y tarjeta "Semana de descarga" cuando corresponda (aplica solo a la próxima sesión: -50 % series, misma carga, RIR >= 3). Setting para silenciar avisos. E2E + docs.

### WP9 — Export/import JSON + backup

Por qué: hoy no hay backup; un reset o cambio de teléfono = pérdida total. Es el ítem más barato que evita el peor daño posible y debe hacerse antes de cualquier "inteligencia".

UX: Ajustes -> "Exportar datos": JSON versionado (schemaVersion) en Downloads/GymApp/backup-YYYYMMDD-HHmm.json vía Storage Access Framework. "Importar": valida versión, reemplaza la base en una transacción con confirmación destructiva. Sin permisos de almacenamiento.

Archivos: data/BackupRepository.kt, ui/GoalsAndSettingsScreens.kt, data/GymDao.kt (consultas para exportar/importar).

Aceptación: exportar e importar en instalación limpia restaura rutinas, sesiones, series y preferencias; archivo corrupto o versión futura -> error claro sin tocar datos; test de round-trip.

Prompt:
    En gym-app implementá WP9 del ROADMAP: export/import JSON. Leé docs/ROADMAP.md (WP9) y docs/PROYECTO.md (modelo de datos). Agregá data/BackupRepository.kt con export/import versionado (schemaVersion) usando Storage Access Framework (ACTION_CREATE_DOCUMENT / ACTION_OPEN_DOCUMENT, sin permisos de almacenamiento). Serializá todas las tablas Room con org.json o kotlinx.serialization (sin librerías pesadas nuevas). UI en Ajustes con confirmación destructiva al importar y validación de versión. Test de round-trip (exportar -> importar -> mismos datos) + E2E + docs.

### WP10 — Timer de descanso en notificación

Por qué: comodidad (no mirar la pantalla). Es lo que Hevy/Strong resuelven con Live Activity/notificación. Costo medio (servicio en primer plano + canal).

UX: notificación persistente con cuenta regresiva y acciones -15/+15/Saltar; se cancela al terminar el descanso o finalizar la sesión. Permiso POST_NOTIFICATIONS en Android 13+ pedido la primera vez que se completa una serie, con explicación.

Archivos: ui/GymViewModel.kt (estado del timer), nuevo servicio/notificación, AndroidManifest.xml.

Aceptación: notificación visible con acciones funcionando; sin permiso no rompe la app; se cancela correctamente.

Prompt:
    En gym-app implementá WP10 del ROADMAP: timer en notificación. Leé docs/ROADMAP.md (WP10) y ui/GymViewModel.kt (timer actual). Agregá una notificación con chronometer (Foreground Service) que refleje el timer de descanso con acciones -15/+15/Saltar; el estado sigue en el ViewModel y la notificación es solo una vista. Canal "Timer de descanso", permiso POST_NOTIFICATIONS en Android 13+ pedido solo la primera vez con explicación. E2E en emulador (notificación visible y acciones) + docs.

### WP11 — Catálogo enriquecido (habilitador)

Por qué: WP1, WP5, WP6 y WP12 necesitan datos que hoy no están: slot/ángulo, plano, longitud, unilateral, perfil de resistencia, equipamiento, contraindicaciones, nivel técnico. Es trabajo de datos y desbloquea las sugerencias con fundamento (tabla del doc 03).

UX/datos: extender ExerciseEntity + migración aditiva; completar SeedCatalog para todos los ejercicios precargados; mostrar la cobertura en el detalle ("Cubre: empuje horizontal de pecho"); para ejercicios custom permitir elegir el patrón con un picker.

Aceptación: todos los ejercicios precargados tienen slot/plano/longitud/equipo/nivel; el detalle lo muestra; los WPs de cobertura funcionan sin datos desconocidos.

Prompt:
    En gym-app implementá WP11 del ROADMAP: catálogo enriquecido. Leé la tabla patrón->músculos->ejercicios de docs/research/03-ciencia-programacion.md y data/SeedCatalog.kt. Agregá a ExerciseEntity los campos slot, plane, length, unilateral, resistanceProfile, technicalLevel, contraindications; migración Room aditiva; completá el seed para todos los ejercicios y permití elegir el patrón en ejercicios custom. Mostralo en el detalle del ejercicio. Tests del seed (todos con slot no vacío) + E2E + docs.

### WP12 — Modo sesión corta

Por qué: "no tengo tiempo" es la causa principal de sesiones salteadas y complementa WP3. Con poco tiempo conviene priorizar compuestos (Simão 2012: los compuestos primero dan mejor rendimiento). No hay ECA de "solo compuestos vs mixto" [X].

UX: opción "Sesión corta (30 min)" al iniciar rutina (o al salir a mitad): elige 3-5 ejercicios priorizando compuestos por orden de rutina, ajusta series si hace falta, muestra tiempo estimado y volumen que se pierde. Si el usuario abandona a mitad: ofrecer "1 serie por patrón pendiente" antes de salir.

Archivos: domain/ShortSessionPlanner.kt, ui/WorkoutScreen.kt, ui/GymApp.kt.

Aceptación: rutina de 5 ejercicios con 30 min -> 3-4 compuestos primero sin repetir patrón; abandonar a mitad ofrece el cierre rápido; tests + E2E.

Prompt:
    En gym-app implementá WP12 del ROADMAP: modo sesión corta. Leé docs/ROADMAP.md (WP12) y docs/research/03-ciencia-programacion.md (sección 9 y R8). Agregá domain/ShortSessionPlanner.kt puro: dado la rutina y los minutos disponibles devuelve 3-5 ejercicios (compuestos primero según orden de rutina, sin repetir patrón) con series ajustadas y una estimación de volumen perdido. UI: opción "Sesión corta (30 min)" al iniciar rutina y al intentar salir de una sesión incompleta ("llevar 1 serie por patrón pendiente"). Tests + E2E + docs.

## 5. No construir (la investigación lo desaconseja)

- Fallo obligatorio en todas las series o en la última de cada ejercicio: sin ventaja sobre no-fallo (Refalo 2023).
- MEV/MAV/MRV como valores medidos: modelo propietario, no evidencia (Pelland 2026).
- Prescripción por %1RM fijo sin calibración: alta variabilidad individual (Whisenant 2003).
- RIR con decimales (2,5): el error humano es de 1-3 reps.
- Readiness/HRV/cuestionarios largos como insumo de carga: sin evidencia de mejorar adaptaciones.
- Deload por calendario fijo o por una sola sesión mala.
- Periodización por bloques automática / cambiar de rutina cada X semanas.
- Feed social, AI coach genérico y gamificación pesada: bloat para un MVP offline (doc 01 sección 3).

## 6. Fuentes

- Apps: tabla comparativa y fuentes en docs/research/01-apps-competencia.md.
- Sobrecarga, RIR, volumen, deload, descanso: docs/research/02-ciencia-sobrecarga.md (26 referencias PubMed).
- Frecuencia, ángulos, sustitutos, día perdido, calentamiento: docs/research/03-ciencia-programacion.md (124 links PubMed).

## 7. Orden sugerido de iteraciones

1. Iteración A (calidad de sesión diaria): WP1 + WP2 + WP7.
2. Iteración B (semana real): WP3 + WP4 + WP12.
3. Iteración C (inteligencia de rutina): WP11 + WP6 + WP5.
4. Iteración D (motivación y plataforma): WP8 + WP9 + WP10.

Antes de cada iteración: gradlew testDebugUnitTest assembleDebug, arrancar el AVD medium_phone (docs/EMULADOR.md), probar el flujo de punta a punta con capturas y actualizar docs/PROYECTO.md.
