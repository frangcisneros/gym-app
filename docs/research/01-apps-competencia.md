# 01 · Apps de entrenamiento consolidadas: qué copiar y qué no

**Fecha de relevamiento:** 2026-11-28. **Método:** descripciones de tienda (App Store/Google Play), notas de versión, help centers oficiales, sitios de producto, reviews de App Store y una comparativa de vendor. **Regla:** los datos de rating/instalaciones son una foto del día; lo marcado **[sin verificar]** no se pudo confirmar en fuente primaria. Los ratings iOS salen de iTunes Search API y los de Android de AppBrain/Google Play.

**Hallazgo transversal:** ninguna app líder hace "magia" con IA en el flujo de logging. Lo que gana es **micro-automatización local**: precargar lo de la última sesión, calcular calentamientos por %, sugerir el próximo peso con una regla explícita, detectar PRs mientras se entrena y recordar el orden real de la sesión. Las funciones que dependen de backend (AI coach, feed social, librerías de 11.000 programas, coaching humano) son las más caras y las menos diferenciales para GymApp, que ya es offline-first.

---

## 1) Tabla comparativa

| App | Tienda (rating / instalaciones) | Features clave de automatización y comodidad | Qué copiamos para GymApp |
|---|---|---|---|
| **Hevy** | iOS 4.9 (106k ratings); Android 4.88 (294k reviews, 5M+ descargas; AppBrain estima 9M) | PREV por ejercicio + columnas de peso/reps desde la rutina; **calculadora de calentamiento** por % configurable con redondeo de discos/mancuernas; tipos de serie tocando el número (W/D/F); **banner de PR en vivo** al tildar la serie; RPE 6-10 (sin RIR separado); reordenar durante la sesión y al guardar elegir **Update Routine vs Keep Original**; supersets con scroll inteligente; rest timer por ejercicio; plate calculator; widgets (agregado, calendario, **rutina del día**); Live Activity iOS/Android; import CSV de Strong y export CSV; Health Connect/HealthKit; import de historial solo desde Strong | Precarga con PREV visible + decisión explícita de pisado; calculadora de calentamiento por % con redondeo; PR en vivo; set types por tap; prompt de "actualizar rutina" tras reordenar; **rutina del día** en widget. Base de referencia del producto |
| **Strong** | iOS 4.9 (108k); Android 4.29 (42k, 1M+) | Warm-up calculator (batch add/update, fórmulas custom, excluido de métricas; PRO al momento del artículo); rest timer **2:00 por defecto que arranca solo**, duración distinta para calentamiento vs trabajo; plate calculator (PRO, barra 20 kg/45 lb configurable); RPE 6-10; Records con mejor real vs "predicho" (solo ≤12 reps); al guardar: **Update Template / Update Values Only / Update Template and Values / Keep Original**; CSV export sin re-import; Health Connect en 6.0; Apple Watch | Defaults de timer por tipo de serie; tabla de récords real vs estimado; granularidad del prompt de plantilla; ver que el export sin import es un callejón |
| **Fitbod** | iOS 4.8 (291k); Android 4.46 (31k, 1M+) | Genera la sesión del día (algoritmo, no catálogo fijo); **warm-up sets automáticos** solo si el peso y el equipamiento permiten una progresión útil (no en bodyweight/accesorio/core/max effort); RiR 0-4+ después de la serie (ajusta futuras cargas); "Max Effort Days" para recalibrar; tras un parate baja los pesos; **swap** deslizando; widget con anillo semanal + próximo entrenamiento (bloqueado 3 días); Live Activities | Reglas de elegibilidad del calentamiento automático; el RiR como feedback opcional de una sola pregunta; anillo semanal en widget. **No copiar** el refresh que borra ediciones previas al start |
| **Boostcamp** | iOS 4.85 (11k); Android 4.76 (14k, 500k+) | **Auto-progresión simple: si se completan todas las reps, +5 lb la próxima sesión**; warmup templates; swaps de ejercicio a mitad de sesión "que conservan los números"; PR flag en sesión; reporte semanal dominical + Wrapped anual; plate calculator; Live Activities; offline; 11.000+ programas y AI coach (Pro) | La regla de progresión más simple que funciona (+incremento cuando se cumplen todas las reps), con override manual; reporte semanal liviano; swap que conserva historial |
| **Alpha Progression** | iOS 4.92 (2.3k); Android instalaciones **[sin verificar]** | **Burbuja de recomendación por serie separada de los campos precargados** (los campos traen la sesión de referencia); motor basado en **10RM estimado**, pesos disponibles en el gym (redondeo), objetivo de reps y RIR; la recomendación puede bajar; calentamiento automático escalado al primer set de trabajo; plate calculator; múltiples gimnasios con inventario; periodización y deloads; reemplazo con lista de ejercicios similares; reordenar arrastrando; al terminar pregunta si aplicar cambios al plan o solo a hoy; récords post-entrenamiento (peso, reps, volumen, e1RM, 10RM) + achievements/streaks; CSV; offline y logging sin cuenta | Recomendación ≠ valor logueado; 10RM como métrica interna; pesos disponibles como constraint duro; "aplicar cambios al plan o solo a hoy"; gimnasios con inventario propio |
| **RepCount** | iOS 4.85 (14k); Android 4.87 (8.5k, 500k+) | Placeholders con pesos/reps de la sesión anterior; target configurable por rutina: **"Latest" (última vez) o "By Routine" (última vez en esa rutina)**; cantidad de warm-up sets definida en la rutina; **auto-completa placeholders al finalizar**; PRs por rango de reps (Premium); CSV export (Premium); Health Connect; Live Activity | Target "última vez vs misma rutina" (más simple que Hevy); validación + autofill de series vacías al cerrar; lugar de los PRs por rango |
| **Juggernaut AI** | iOS 4.85 (5.6k); Android existe, instalaciones **[sin verificar]** | **Daily Readiness**: cuestionario corto (sueño, nutrición, fuerza, recuperación) que ajusta la sesión del día; ajustes set-by-set y de programa; selección de ejercicios por puntos débiles; planificación de intentos para competir; suscripción | Readiness de 3-4 preguntas con ajuste de un tap; targets set-by-set. El resto es powerlifting-specific |
| **RP Hypertrophy** | iOS 4.41 (340); Android **[sin verificar]** | Sube peso ~% por semana; **si el próximo incremento no existe, agrega una rep por serie**; ajusta series según pump/soreness/volumen reportados; **Replace con filtro por equipamiento + checkbox "Repeat" para que el cambio sea recurrente**; día salteado: "Skip workout" (irreversible) o "Relabel" a otro día; deload week; RIR target por serie; sin timer de descanso (review) | El checkbox "Repeat/por defecto" al reemplazar (memoria de sustitución); skip vs relabel; regla "incremento imposible → +rep" |
| **Caliber** | iOS 4.84 (7k); Android **[sin verificar]** | Planes diseñados por coaches (Plus); Strength Score y balance muscular; "Workout Circles" (compartir PR con amigos); sync con health; conexión de datos con ChatGPT/Claude; coaching humano 1:1 (premium) | Casi nada del flujo de logging; el Strength Score es un extra de retención, no de comodidad |
| **Ladder** | iOS 4.95 (228k); Android **[sin verificar]** | Plan diario nuevo cada semana creado por coaches, coaching en audio, timer, journal de peso/reps; entrenamiento "guiado", sin automatización de progresión documentada [sin verificar] | Claridad de "cuál es el próximo entrenamiento" y audio-coaching; nada del motor |
| **FitNotes** | iOS 4.46 (1.5k); Android es la plataforma madura, instalaciones **[sin verificar]** | **Offline-first sin cuenta**; rutinas multi-día, supersets; **progression rules por ejercicio** (ajustan el target de la próxima sesión); warm-up sets; rest timers; resumen al terminar con PRs, progreso de metas y volumen vs sesión anterior + **sugerencia para la próxima**; CSV export/import y backups locales; "Continue From" | El modelo más cercano a GymApp: reglas de progresión por ejercicio editables, resumen con sugerencia y backup local. No requiere ningún servidor |
| **MacroFactor Workouts** | iOS 4.84 (5k); Android **[sin verificar]** | Plan adaptativo; **smart warm-up planning**; swap de ejercicios con sugerencias; RIR, parciales y myoreps; rest timers; plate calculator; perfiles de gimnasio; rutinas de Jeff Nippard; solo suscripción | Swap con sugerencias; warm-up "inteligente" (derivado del peso de trabajo); perfiles de gimnasio |
| **Stronger by Science** | No hay app propia de entrenamiento: los programas SBS se distribuyen como planillas (Google Sheets/Excel). La app del equipo es **MacroFactor Workouts** (misma empresa) | Programas periodizados en spreadsheet; sin logging nativo | Nada directo; confirma que una app local con buenas reglas puede competir contra un spreadsheet |

**Nota sobre "instalaciones":** Google Play no publica el número exacto y AppBrain lo estima; se usa el orden de magnitud. iOS no publica descargas, solo ratings. La tabla refleja el dato más cercano disponible a la fecha de corte.

### 1.b) Qué recuerda exactamente cada app y cuándo lo pisa

| App | Qué muestra precargado | Cuándo lo pisa | Prueba |
|---|---|---|---|
| **Hevy** | Columnas de peso/reps = valores de la rutina; columna PREV = última sesión (ajuste "cualquier workout" o "misma rutina") | Los valores de rutina se actualizan al guardar salvo que se desactive "Update Routine Values"; **con rango de reps activo no se actualizan**. Reordenar/agregar/quitar pide Update Routine vs Keep Original | [artículo](https://help.hevyapp.com/hc/en-us/articles/34105442929943-Previous-Workout-Values-Vs-Routine-Values-How-to-Adjust-in-Settings) |
| **Strong** | Campos con los valores de la plantilla; la sesión anterior queda visible para comparar **[detalle de prefill sin verificar]** | Al guardar: Update Template / Update Values Only / Update Template and Values / Keep Original (se puede ocultar el prompt) | [artículo](https://help.strongapp.io/article/177-update-template) |
| **RepCount** | Placeholders = última sesión; target por rutina "Latest" o "By Routine" | Al finalizar, autocompleta placeholders vacíos (validación); los valores se confirman con el log | [artículo](https://www.repcountapp.com/support/article/39-what-is-routine-targets) |
| **Alpha Progression** | Campos = sesión de referencia; la recomendación nueva va en una burbuja aparte | Al guardar pregunta si aplicar cambios al plan o solo a la sesión de hoy | [artículo](https://alphaprogression.com/en/blog/alpha-progression-progression-recommendations) |
| **Fitbod** | Sesión generada con pesos sugeridos | Un refresh (nuevo workout, cambio de equipo, sync de salud) **descarta ediciones previas al start**; tap Start Workout las fija | [artículo](https://help.fitbod.me/hc/en-us/articles/42333470514455-Why-did-my-workout-change-Understanding-workout-refreshes) |
| **RP Hypertrophy** | Peso/reps/series prescritos para la semana del mesociclo | Se pueden sobrescribir manualmente en cualquier momento; el reemplazo con "Repeat" persiste el cambio | [artículo](https://help.rpstrength.com/hc/en-us/articles/43864744488599-Hypertrophy-App-Progressions) |
| **Boostcamp** | Programa con progresión definida | Auto-progresión al cerrar la sesión (+5 lb si se cumplen todas las reps); el swap conserva los números | [App Store](https://apps.apple.com/us/app/boostcamp-workout-tracker/id1529354455) |
| **FitNotes** | Targets según las progression rules del ejercicio | Las reglas ajustan el target de la próxima sesión; el resumen da la sugerencia para la siguiente | [App Store](https://apps.apple.com/us/app/fitnotes-workout-tracker/id1059245195) |
| **Juggernaut AI** | Sesión ajustada por readiness previo | Ajustes intra-sesión y de programa con cada set logueado | [sitio](https://www.juggernautai.app/) |

**Lectura para GymApp:** la decisión de pisado debe ser explícita y local (un toggle por rutina + un diálogo al guardar). El peor patrón es el de Fitbod (pisar ediciones sin preguntar) y el de Hevy con rango de reps (un caso borde que sorprende). 

### 1.c) Cómo muestran PRs y celebraciones

- **Hevy:** banner de PR en vivo al tildar la serie (9 tipos: peso máximo, mejor 1RM, volumen de serie/sesión, más reps, tiempo/distancia) + tabla de "set records" por cantidad de reps + PRs guardados por ejercicio. No se documentan medallas/insignias; la celebración es un banner efímero.
- **Strong:** pantalla de Records con mejor real vs "predicho" por cantidad de reps (solo ≤12 reps) y gráficos; sin celebración en vivo documentada.
- **Alpha Progression:** al terminar lista **todos** los récords superados (peso, reps, volumen, 1RM y 10RM estimados, mejor por grupo muscular) + achievements y streaks.
- **Boostcamp:** PR flag durante la sesión, reporte dominical y "Wrapped" anual; comparativa de fuerza 0-100 (Pro).
- **RepCount:** PRs por rango de reps, histórico y por año (Premium), sin celebración en vivo clara.
- **Fitbod:** Records/historial por ejercicio con Estimated Strength, no celebraciones.
- **FitNotes:** resumen al terminar con PRs nuevos, progreso de metas y volumen vs sesión anterior.

**Lectura:** en las apps revisadas las medallas/insignias no son la mecánica central; lo que funciona es **detección inmediata + resumen honesto**. Un banner sobrio y una pantalla de cierre con comparación contra la sesión anterior cubren el 90% del efecto motivacional sin gamificación pesada.

---

## 2) Top 10 features a implementar (ordenadas por valor/costo para app offline sin backend)

Criterio: valor diario para el usuario en el gimnasio ÷ esfuerzo de implementación en Room + Compose, sin red. Las cinco primeras son S o S/M y de alto impacto; las M se justifican por reducción de fricción acumulada.

### 1. Precarga de la última sesión con columna PREV y política de pisado explícita — S
UX: al abrir un ejercicio, los campos de peso/reps se llenan con lo de la última vez (o con lo de la última vez **en esa rutina**, toggle por rutina); una columna PREV al lado muestra el registro histórico sin ocupar el campo editable; si el usuario cambia el peso durante la sesión, ese valor nunca se pisa solo; al guardar, una sola decisión "¿actualizar los valores objetivo de la rutina?" (default: sí cuando no hay rango de reps, no cuando lo hay).
Detalles copiados: Hevy (PREV + Update Routine Values), RepCount (Latest vs By Routine, autofill de placeholders vacíos), Alpha (campos con sesión de referencia).
Esfuerzo: S (2 tablas ya existentes + preferencia por rutina + un diálogo al guardar).

### 2. Generador de series de calentamiento por % del peso de trabajo — S/M
UX: un botón "Agregar calentamiento" en el menú del ejercicio abre un mini-editor con la fórmula global editable (ej. 40%×8, 60%×5, 80%×3), redondeo por discos y por mancuernas, y un preview de los kg resultantes; se insertan arriba de las series de trabajo, etiquetadas W, y se pueden borrar o convertir a serie normal. Se recalculan desde el peso de trabajo planeado, no se guardan rígidas semana a semana.
Detalles copiados: Hevy (método editable + redondeo), Strong (lote y exclusión de métricas), Fitbod (no generar si no hay rango útil), Alpha (escalado al primer set de trabajo).
Esfuerzo: S/M (matemática simple + config; el redondeo por inventario es el 30% del trabajo).

### 3. Doble progresión con sugerencia visible y override — M
UX: por ejercicio, una regla editable: "si completé todas las series con reps ≥ objetivo superior y RIR ≤ objetivo, subir +2,5 kg (o +1 rep si el incremento no existe)"; la app muestra una **burbuja de sugerencia** separada del campo (estilo Alpha) y el usuario decide; si falla dos sesiones seguidas, sugiere bajar 5-10% (auto-deload suave) con un tap. Nada se aplica sin confirmación; el historial muestra qué recomendó y qué se hizo.
Detalles copiados: Boostcamp (+5 lb al cumplir reps), Alpha (10RM + pesos disponibles + RIR), RP (incremento imposible → +rep), Fitbod (tras un parate baja pesos), Strong (update template con opciones).
Esfuerzo: M (reglas por ejercicio + cálculo de e1RM/10RM + UI de sugerencia).

### 4. RIR/RPE y fallo en un tap — S
UX: un selector compacto 0-4 RIR (o 6-10 RPE mapeado, con la explicación de cuántas reps quedaban) aparece al tildar la serie, con default tomado del objetivo de la rutina; "fallo" es un toggle aparte y no cambia las reps registradas (se registra la última rep completada). La columna PREV muestra el RIR de la vez anterior. Pensado para ≤1 tap extra por serie.
Detalles copiados: Hevy (escala 6-10 con descripciones, PREV de RPE), Strong (mapa RPE-RIR), Fitbod (RiR una vez por grupo tras el último set del superset), RP (RIR target por serie).
Esfuerzo: S (chips + enum + columna en Room).

### 5. PR en vivo + resumen de cierre — S
UX: al tildar una serie, si supera el récord se muestra un banner no bloqueante (peso máximo, e1RM estimado, volumen de serie, más reps) que desaparece solo; el detalle queda en el historial de PRs. Al finalizar, una pantalla de resumen con "levantaste X más que la sesión anterior" por ejercicio, récords del día y volumen total, con opción de compartir una imagen.
Detalles copiados: Hevy (Live PR, 9 tipos de PR), Alpha (lista de récords post-entrenamiento + achievements), Boostcamp (PR flag en sesión + reporte semanal), Strong (récords real vs predicho).
Esfuerzo: S/M (detección incremental + pantalla de resumen; evitar gráficos pesados en v1).

### 6. Memoria del orden real y de sustituciones frecuentes ("reemplazar por defecto") — M
UX: si durante la sesión se reordena, se agrega o se quita un ejercicio, al guardar se pregunta una vez "¿actualizar la rutina?" (sí / solo esta sesión). Al reemplazar un ejercicio por equipamiento ocupado, la lista sugiere primero los sustitutos ya usados para ese ejercicio y un checkbox "usar siempre este reemplazo" guarda el par (ejercicio original → sustituto, motivo equipo) para futuras sugerencias; nunca reemplaza automáticamente.
Detalles copiados: Hevy (Update Routine vs Keep Original solo si hubo cambios estructurales), Strong (4 opciones de actualización), RP (**Repeat** en Replace), Alpha (similares + pregunta plan/hoy), RepCount (orden y notas por rutina).
Esfuerzo: M (tabla de pares sustituto + ranking simple + diálogo al guardar).

### 7. Detección de sesiones salteadas y semana flexible — M
UX: la rutina se agenda por **"Día 1/2/3"** más que por días de la semana (default), y si una sesión programada no se hizo, al abrir la app aparece "Sesión del martes pendiente" con tres opciones: moverla al próximo día libre, marcarla como salteada (con confirmación, irreversible) o dejarla pendiente y seguir con la siguiente. Nunca se reprograma en silencio. Un badge de "pendientes" evita la culpa difusa.
Detalles copiados: RP (Skip vs Relabel, skip irreversible), Fitbod (recalcula según recuperación en lugar de calendario), Juggernaut (readiness ajusta la sesión del día).
Esfuerzo: M (estado de sesión + calendario local + reglas de arrastre; sin notificaciones push, solo locales).

### 8. Timer de descanso automático + Live Activity/notificación — S/M
UX: al tildar la serie arranca solo el timer (default 120 s, calentamiento 60 s, configurable por ejercicio y por tipo); botones −15 s / +15 s / skip; en supersets no arranca hasta completar la ronda (decisión de diseño propia); la notificación persistente muestra serie actual, próxima serie y cuenta regresiva, y permite marcar la serie sin abrir la app. Drop set no inicia timer.
Detalles copiados: Strong (2:00 default, duración separada warm-up/trabajo), Hevy (Live Activity con ajuste de 15 s y completar serie), Fitbod (notificación al terminar), Boostcamp (Live Activities).
Esfuerzo: S/M (foreground service + NotificationCompat; la parte "bonita" es opcional).

### 9. Calculadora de discos con inventario y redondeo — S
UX: al tocar el campo de peso de un ejercicio de barra, un panel muestra los discos por lado para el peso objetivo y la barra configurada (20 kg/45 lb default), con barras alternativas; si el peso exacto no es alcanzable, ofrece el más cercano por debajo/arriba. La misma configuración de discos y mancuernas alimenta el redondeo de las sugerencias de progresión y del calentamiento.
Detalles copiados: Hevy (calculadora + placas custom), Strong (barra por ejercicio), Alpha/Boostcamp (redondeo como constraint del motor).
Esfuerzo: S (función pura + preferencias; reutilizable por features 2 y 3).

### 10. Export/import CSV + backup local + Health Connect — M
UX: exportar todo a CSV (sesiones, series, PRs) y un backup JSON restaurable desde el dispositivo; importar CSV propio y, si el formato coincide, el de otra app (best-effort, con preview y conteo de filas); escribir entrenamientos a Health Connect (solo lectura/escritura de sesión y duración, sin pedir cuentas). Cero login.
Detalles copiados: FitNotes (CSV import/export + backups), Hevy (export e import solo-Desde-Strong), RepCount (export Premium), Strong (export sin re-import), Fitbod (offline parcial con sync posterior).
Esfuerzo: M (serialización estable, validación y UI de import; Health Connect es un binding acotado).

**Descartadas del top 10 por ahora:** gráficos avanzados por músculo (valor de retención, no de comodidad), récords por rango de reps con tabla completa (ya cubierto por PR simple), perfiles de gimnasio múltiples (post-MVP sobre la feature 9), audio-coaching (Ladder), AI coach (ver sección 3).

---

## 3) No copiar

- **Feed social, follows, leaderboards y comparación pública de levantamientos (Hevy).** Requiere backend, moderación y suma superficie de privacidad; no mejora el acto de entrenar offline. El costo de mantenimiento supera el valor para una app local.
- **AI coach / generación de programas con LLM (Hevy Trainer, Boostcamp AI Coach, Fitbod "AI").** Depende de servidor, es difícil de auditar y de explicar, y convierte cada sugerencia en una caja negra. Nuestro diferencial es una regla explícita y editable; la "IA" de estas apps es, en los hechos, un algoritmo determinístico (Hevy lo aclara: "no rely on AI").
- **Librerías de 11.000 programas / 400-1000 ejercicios con video profesional (Boostcamp, Fitbod, Hevy).** Es un problema de contenido y licencias, no de ingeniería; con ~20 ejercicios con GIF ya se cubre el entrenamiento de fuerza típico.
- **Nutrición, calorías, cardio, pasos, Strava, Apple Watch/Wear OS (Caliber, Fitbod, Hevy, Strong).** Cada integración es superficie de mantenimiento y testing; el reloj nativo es un proyecto aparte. Health Connect alcanza como primer puente.
- **Coaching humano, chat con coach, videollamadas (Caliber, Ladder).** Es un negocio de servicio, no una feature de app.
- **Paywall sobre lo básico (Strong: warm-up y plate calculator como PRO; RepCount: PRs y export como Premium).** No bloquear logging, historial, cálculos de calentamiento, PRs ni export: son exactamente las features que generan confianza y retención offline.
- **Auto-avance al próximo ejercicio al tildar la última serie (reportado como molesto en review de Alpha Progression).** Impide agregar una serie, un drop set o corregir; la app debe esperar acción explícita.
- **Refresh que descarta ediciones hechas antes de empezar (Fitbod).** Toda edición del usuario debe quedar; si hay que regenerar, preguntar y nunca borrar en silencio.
- **Inicio de mesociclo obligatorio en lunes / calendario rígido (review de RP Hypertrophy).** Nuestra semana debe poder empezar en cualquier día y las sesiones moverse.
- **Taxonomía muscular obligatoria para ejercicios custom (review de RP).** Permitir ejercicios sin grupo muscular perfecto, o con grupo "otro", para no trabar el alta.
- **Cuenta obligatoria y sync en la nube (Hevy, RepCount, Boostcamp).** Rompe el offline-first y agrega auth, backend y soporte; el backup local + export cubre el 90% de la necesidad.
- **Wrapped anual, streaks agresivos, notificaciones de culpa.** Retención vacía; con un reporte semanal sobrio alcanza (Boostcamp lo hace bien, pero es lo primero que se puede recortar).

---

## 4) Fuentes

### Tiendas y metadata
- Hevy — App Store: https://apps.apple.com/us/app/hevy-workout-tracker-gym-log/id1458862350 · Play: https://play.google.com/store/apps/details?id=com.hevy · AppBrain (stats): https://www.appbrain.com/app/hevy-workout-tracker/com.hevy
- Strong — App Store: https://apps.apple.com/us/app/strong-workout-tracker-gym-log/id464254577 · Play: https://play.google.com/store/apps/details?id=io.strongapp.strong · AppBrain: https://www.appbrain.com/app/strong-workout-tracker-gym-log/io.strongapp.strong
- Fitbod — App Store: https://apps.apple.com/us/app/fitbod-gym-fitness-planner/id1041517543 · Play: https://play.google.com/store/apps/details?id=com.fitbod.fitbod · AppBrain: https://www.appbrain.com/app/fitbod-workout-gym-planner/com.fitbod.fitbod
- Boostcamp — App Store: https://apps.apple.com/us/app/boostcamp-workout-tracker/id1529354455 · Play: https://play.google.com/store/apps/details?id=com.bpmhealth.boostcamp · AppBrain: https://www.appbrain.com/app/boostcamp/com.bpmhealth.boostcamp
- Alpha Progression — App Store: https://apps.apple.com/us/app/alpha-progression-gym-tracker/id1462277793 · Play: https://play.google.com/store/apps/details?id=com.alphaprogression.alphaprogression
- RepCount — App Store: https://apps.apple.com/us/app/repcount-gym-workout-tracker/id594982044 · Play: https://play.google.com/store/apps/details?id=sp.repcount · AppBrain: https://www.appbrain.com/app/repcount-workout-tracker/sp.repcount
- Juggernaut AI — App Store: https://apps.apple.com/us/app/juggernautai/id1515756471 · Play: https://play.google.com/store/apps/details?id=com.jtsstrength.juggernautai
- RP Hypertrophy — App Store: https://apps.apple.com/us/app/rp-hypertrophy/id1555614554
- Caliber — App Store: https://apps.apple.com/us/app/caliber-strength-training/id1482405410
- Ladder — App Store: https://apps.apple.com/us/app/ladder-strength-training-plans/id1502936453
- FitNotes — App Store: https://apps.apple.com/us/app/fitnotes-workout-tracker/id1059245195
- MacroFactor Workouts — App Store: https://apps.apple.com/us/app/macrofactor-workouts-tracker/id6737156524
- Metadata y ratings iOS vía iTunes Search API: https://itunes.apple.com/lookup?id=1458862350 (mismo endpoint para cada id) · Reviews: https://itunes.apple.com/us/rss/customerreviews/page=1/id=1458862350/sortby=mosthelpful/json

### Help centers y documentación oficial
- Hevy — Previous Workout Values vs Routine Values: https://help.hevyapp.com/hc/en-us/articles/34105442929943-Previous-Workout-Values-Vs-Routine-Values-How-to-Adjust-in-Settings · Cómo usar previous values: https://help.hevyapp.com/hc/en-us/articles/36011896355479-How-to-Use-Previous-Workout-Values-to-Improve-Performance-in-Hevy · Warm-up calculator: https://help.hevyapp.com/hc/en-us/articles/35650921359639-How-to-Use-the-Warm-Up-Calculator-for-Percentage-Based-Warm-Up-Sets · Set types: https://help.hevyapp.com/hc/en-us/articles/34896293707927-Set-Types-in-Hevy-Explained-Drop-Sets-Warm-Up-Sets-and-More · Update routine vs keep: https://help.hevyapp.com/hc/en-us/articles/38387296276375-Update-Routine-vs-Keep-Original-Routine · PRs: https://help.hevyapp.com/hc/en-us/articles/35649367857175-Personal-Records-PRs-and-Set-Records-Explained-How-They-Work-in-the-Hevy-App · Live PR: https://help.hevyapp.com/hc/en-us/articles/36012016405655-Hevy-Live-PR-Notifications-Get-Instant-Updates-on-Your-Best-Lifts · RPE vs RIR: https://help.hevyapp.com/hc/en-us/articles/34490600233111-RPE-vs-RIR-What-They-Mean-and-How-to-Use-Them-in-Hevy · Widgets: https://help.hevyapp.com/hc/en-us/articles/36956630666647-Hevy-App-Widgets-Explained-Setup-Features-and-How-to-Use-Them · Live Activity: https://help.hevyapp.com/hc/en-us/articles/35649846517399-How-to-Use-Hevy-s-Live-Activity-on-iOS-and-Android · Trainer: https://help.hevyapp.com/hc/en-us/articles/38385724273047-Hevy-Trainer-Explained-How-It-Builds-Your-Workout-Program · Trainer settings: https://help.hevyapp.com/hc/en-us/articles/43572343844247-How-Hevy-Trainer-Settings-Work · Import/export: https://help.hevyapp.com/hc/en-us/articles/38001424401943-How-to-Import-Strong-App-CSV-Files-and-Export-Your-Data-in-Hevy · Calendario/streak: https://help.hevyapp.com/hc/en-us/articles/35380117933207-Track-Your-Workout-Consistency-with-the-Calendar-and-Streak-Features
- Strong — Warm-up calculator: https://help.strongapp.io/article/171-warm-up-calculator · Set tags: https://help.strongapp.io/article/166-set-tags · Rest timer: https://help.strongapp.io/article/231-rest-timer · Plate calculator: https://help.strongapp.io/article/169-plate-calculator · RPE: https://help.strongapp.io/article/230-about-rpe · Records: https://help.strongapp.io/article/216-exercise-records-screen · Update template: https://help.strongapp.io/article/177-update-template · Export: https://help.strongapp.io/article/235-export-workout-data · Health Connect: https://help.strongapp.io/article/254-google-fit-health-connect-integration
- Fitbod — Warm-up sets: https://help.fitbod.me/hc/en-us/articles/360006337634-Warm-Up-Sets · Cómo decide peso/series/reps: https://help.fitbod.me/hc/en-us/articles/43489869175063-How-does-Fitbod-decide-my-sets-reps-and-weight · Cómo adapta la carga: https://help.fitbod.me/hc/en-us/articles/43492523917207-How-does-Fitbod-adapt-as-I-get-stronger · RiR: https://help.fitbod.me/hc/en-us/articles/360033133174-Reps-in-Reserve-RiR-Formerly-Exertion-Rating-RPE · Refresh y ediciones descartadas: https://help.fitbod.me/hc/en-us/articles/42333470514455-Why-did-my-workout-change-Understanding-workout-refreshes · Editar/sustituir: https://help.fitbod.me/hc/en-us/articles/360006335593-Editing-Workouts-in-Fitbod · Widget: https://help.fitbod.me/hc/en-us/articles/360058341233-iOS-Widget · Offline: https://help.fitbod.me/hc/en-us/articles/360006572594-Can-I-use-Fitbod-without-an-internet-connection · My Plan: https://help.fitbod.me/hc/en-us/articles/34336407191191-My-Plan
- Boostcamp — App Store (descripción con auto-progresión y swaps): https://apps.apple.com/us/app/boostcamp-workout-tracker/id1529354455 · Producto: https://www.boostcamp.app/
- Alpha Progression — Cómo funcionan las recomendaciones: https://alphaprogression.com/en/blog/alpha-progression-progression-recommendations · Guía completa: https://alphaprogression.com/en/blog/alpha-progression-guide · Generador de plan: https://alphaprogression.com/en/blog/alpha-progression-workout-plan-generator
- RepCount — Targets Latest vs By Routine: https://www.repcountapp.com/support/article/39-what-is-routine-targets · Previous faltantes/autofill: https://www.repcountapp.com/support/article/22-weight-and-reps-are-not-carried-over-to-the-next-workout-what-am-i-doing-wrong · Planificar rutinas (warm-up sets): https://www.repcountapp.com/support/article/49-how-can-i-plan-my-workouts · Health Connect: https://www.repcountapp.com/support/article/82-what-is-health-connect · Features: https://www.repcountapp.com/features
- Juggernaut AI — Sitio y readiness: https://www.juggernautai.app/ · FAQ: https://www.juggernautai.app/faq
- RP Hypertrophy — Progressions: https://help.rpstrength.com/hc/en-us/articles/43864744488599-Hypertrophy-App-Progressions · Missing a day: https://help.rpstrength.com/hc/en-us/articles/43864772559383-Missing-A-Day-of-Training · Replace an exercise: https://help.rpstrength.com/hc/en-us/articles/45081825280535-Replace-an-Exercise · RIR: https://help.rpstrength.com/hc/en-us/articles/43549386649751-RIR-Reps-in-Reserve · Deload: https://help.rpstrength.com/hc/en-us/articles/45081499825175-Deload-Week
- Caliber — FAQs: https://caliberstrong.com/faqs/
- Ladder — Sitio: https://www.joinladder.com/ · App Store: https://apps.apple.com/us/app/ladder-strength-training-plans/id1502936453
- FitNotes — App Store (descripción de progression rules y resumen): https://apps.apple.com/us/app/fitnotes-workout-tracker/id1059245195
- MacroFactor Workouts — App Store: https://apps.apple.com/us/app/macrofactor-workouts-tracker/id6737156524

### Changelogs / notas de versión revisadas (vía App Store, nov-2026)
- Hevy 3.2.8 (20-11-2026): integración con Claude, Hevy Trainer pasa a 12-20 reps en ejercicios difíciles de progresar (ej. laterales). Fuerte señal de "rep-range adaptativo" para ejercicios con incrementos grandes.
- Strong 6.6.0 (19-11-2026): Live Sync watch/iPhone, notas con formato, timezone por workout.
- Boostcamp 269 (12-11-2026): fixes generales. Alpha 7.7.1 (14-11-2026): más opciones de export (email/CSV/clipboard) y fix de achievements. RepCount 10.15.0 (25-11-2026): CSV export más consistente e incluye tipo de serie. Fitbod 8.40.0 (20-11-2026): fixes. JuggernautAI 3.1.0 (11-11-2026): unidades separadas por perfil/ejercicio y redondeo de pesos sugeridos. Caliber 5.18.0 (03-11-2026): calendario, actividades y fotos de progreso. FitNotes 3.5.3 (31-10-2026): ajustes de "Continue From" y salud.
- Comparativa de vendor usada solo como contraste, no como fuente de hechos: https://alphaprogression.com/en/blog/best-strength-training-apps

### Reviews leídas (muestra, App Store)
- RP Hypertrophy: quejas por falta de timer de descanso, obligación de empezar el meso en lunes y necesidad de conexión. https://itunes.apple.com/us/rss/customerreviews/page=1/id=1555614554/sortby=mosthelpful/json
- Alpha Progression: queja por auto-avance al terminar la última serie (impide agregar drop set). https://itunes.apple.com/us/rss/customerreviews/page=1/id=1462277793/sortby=mosthelpful/json
- Hevy: elogio de "reemplazar y agregar ejercicios fácil en el gym"; PREV y progresión como motivo de uso. https://itunes.apple.com/us/rss/customerreviews/page=1/id=1458862350/sortby=mosthelpful/json
- Strong: usuarios de años valoran simplicidad y timer; queja por no registrar duración total ni calorías (no copiar: fuera de alcance). https://itunes.apple.com/us/rss/customerreviews/page=1/id=464254577/sortby=mosthelpful/json

---

### Resumen ejecutivo en 5 líneas
1. El estándar de comodidad es: PREV visible + precarga editable + 1 tap por serie; todo lo demás es incremental.
2. La automatización que más valor por costo tiene es la de reglas explícitas (calentamiento por %, doble progresión, PR en vivo), no la generación con IA.
3. La "memoria" que diferencia es la del orden y los reemplazos reales de la sesión, con confirmación al guardar.
4. Lo salteado se resuelve con estados claros (pendiente/movida/salteada), no con reprogramación silenciosa.
5. El mayor anti-patrón del mercado es el paywall sobre cálculos y export; GymApp debe mantener eso libre y local.
