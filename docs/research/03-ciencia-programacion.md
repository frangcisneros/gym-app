# 03 — Programación del entrenamiento: frecuencia, cobertura de patrones, día perdido y calentamiento

**Alcance.** Evidencia sobre frecuencia, full body vs split, redundancia de ejercicios por patrón/ángulo, sustitución, redistribución de volumen, deload, calentamiento y selección de ejercicios con poco tiempo, traducida a reglas para GymApp. Complementa [02 — sobrecarga y autorregulación](02-ciencia-sobrecarga.md): no repite RIR, progresión ni dosis de volumen salvo lo necesario. **Búsqueda:** Europe PMC/PubMed, 2026-11-28, priorizando RS/MA y ECAs. **No se modificó código de la app.**

**Etiquetas:** [MA] meta-análisis/RS · [ECA] ensayo aleatorizado · [OBS] observacional/mecanicista · [X] extrapolación razonada (no medida directamente) · [SV] sin verificar / sin respaldo directo.

> **Revisión 2026-11-28 (post-review):** corregidas R1 (`unilateral` fuera del hardcode, buckets unilaterales ≠ bilaterales), R2 (el slot faltante sólo alerta si hay redundancia; dorsal ya no exige SH_EXT y gemelo no exige sentado), R3 (la alerta FALTANTE ahora trae el grupo en `ejercicios`), R5 (la opción C ya no anula su propio tope de sesión), R6 (piso de peso del equipo y deduplicación de rampas) y R7 (deload con 2+ criterios, misma carga).

---

## Resumen ejecutivo

1. **Frecuencia 2×/semana por músculo:** el MA de 2016 halló ventaja con volumen equiparado (ES 0,49 vs 0,30), pero el de 2019 (25 estudios) **no** halló diferencia; Pelland 2026 encontró efecto de frecuencia ≈ nulo para hipertrofia y positivo para fuerza. La frecuencia es una **herramienta de distribución del volumen**, no un fin ([Schoenfeld 2016](https://pubmed.ncbi.nlm.nih.gov/27102172/); [Schoenfeld 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/); [Pelland 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)).
2. **Full body vs split:** equivalentes en fuerza e hipertrofia con volumen equiparado (14 estudios) y una rutina full body de 2 días/semana igualó a un split de 4 sesiones ([Ramos-Campo 2024](https://pubmed.ncbi.nlm.nih.gov/38595233/); [Pedersen 2022](https://pubmed.ncbi.nlm.nih.gov/35568897/)).
3. **Mínimo efectivo:** ~4 series/músculo/semana con 6–15 RM alcanza para mejorar fuerza/masa; 12–20 series/semana es el rango de hipertrofia en entrenados; la curva tiene rendimientos decrecientes ([Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/); [Baz-Valle 2022](https://pubmed.ncbi.nlm.nih.gov/35291645/); [Pelland 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)).
4. **Redundancia:** el estímulo es específico por región y ángulo (Wakahara 2013; Zabaleta-Korta 2021/2023; Kassiano 2023), pero variar ejercicios al azar no agrega hipertrofia (solo motivación) ([Baz-Valle 2019](https://pubmed.ncbi.nlm.nih.gov/31881066/)). Cubrir patrones faltantes > acumular ejercicios del mismo ángulo.
5. **Sustitución:** mismo músculo primario + mismo patrón + equipo disponible; el perfil de resistencia y la longitud cambian el énfasis regional y deben declararse, no ignorarse.
6. **Día perdido:** redistribuir con tope de +50% de series por sesión; evitar el mismo grupo en días consecutivos como default; si no quedan días, aceptar 1×/semana esa semana.
7. **48–72 h entre sesiones del mismo grupo** es una **heurística práctica** (rendimiento y confort), no una ley: dos días consecutivos no mostraron peor adaptación a 12 semanas, aunque el dolor/fatiga residual existe ([Yang 2018](https://pubmed.ncbi.nlm.nih.gov/29967584/); [Marshall 2021](https://pubmed.ncbi.nlm.nih.gov/34350481/); [Cheung 2003](https://pubmed.ncbi.nlm.nih.gov/12617692/)).
8. **Deload:** 1 semana, volumen −40/−50%, misma frecuencia y ejercicios; reducir carga es opcional. La abstinencia total cuesta fuerza; reducir volumen/frecuencia no afectó hipertrofia en estudios cortos ([Coleman 2024](https://pubmed.ncbi.nlm.nih.gov/38274324/); [Pancar 2026](https://pubmed.ncbi.nlm.nih.gov/41730991/); [Rogerson 2024](https://pubmed.ncbi.nlm.nih.gov/38499934/)).
9. **Calentamiento:** general + específico supera al específico solo; la rampa debe llegar a ~80% del peso de trabajo; pocas reps con carga baja no alcanzan ([Abad 2011](https://pubmed.ncbi.nlm.nih.gov/21544000/); [Viveiros 2024](https://pubmed.ncbi.nlm.nih.gov/39593476/); [Ribeiro 2020](https://pubmed.ncbi.nlm.nih.gov/32971729/)).
10. **Poco tiempo:** compuestos primero (más volumen total y fuerza en el primer ejercicio), mínimo 1 empuje de rodilla + 1 tirón + 1 empuje; supersets casi duplican densidad ([Simão 2012](https://pubmed.ncbi.nlm.nih.gov/22292516/); [Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).

---

## 1. Frecuencia 2×/semana por grupo vs 1× con volumen equiparado

**Hallazgo 2016.** MA de 10 estudios: la frecuencia alta produjo mayor efecto de hipertrofia que la baja (ES 0,49 ± 0,08 vs 0,30 ± 0,07; p = 0,002). Conclusión de los autores: entrenar los grupos musculares grandes **al menos 2×/semana**; 3× vs 2× quedó indeterminado y los análisis de subgrupos por frecuencia de sesión no pudieron estimarse por tamaño muestral insuficiente ([Schoenfeld et al., 2016](https://pubmed.ncbi.nlm.nih.gov/27102172/)).

**Hallazgo 2019 (corrige el anterior).** MA de 25 estudios: **sin diferencia significativa** entre frecuencias con volumen equiparado (medidas directas, entrenados, tren superior/inferior). El meta-regresión de estudios **no** equiparados sí favoreció frecuencias altas, con magnitud modesta entre 1 y 3+ días/semana. Conclusión: con el volumen fijado, la frecuencia no impacta de forma significativa ni relevante la hipertrofia; se puede elegir por preferencia ([Schoenfeld et al., 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/)).

**Actualización 2026.** 67 estudios y 2058 participantes; cuantificación "fraccional" (directa = 1; indirecta = 0,5), la que mejor predijo adaptaciones. Volumen: pendiente positiva para hipertrofia y fuerza con **rendimientos decrecientes** (más marcados en fuerza). Frecuencia: para **hipertrofia** la probabilidad posterior de efecto > 0 fue < 100% (compatible con efecto nulo); para **fuerza**, 100% positiva con retornos decrecientes ([Pelland et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)).

**Lectura integrada [X].** La frecuencia 2× es preferible *operativamente* porque: (a) reparte el volumen en sesiones de mejor calidad; (b) da margen si se pierde un día; (c) mejora fuerza según Pelland. Pero **no** hay que "recuperar frecuencia" duplicando un grupo en 24 h: con el volumen semanal mantenido, 1×/semana temporal conserva la hipertrofia (Schoenfeld 2019). Para objetivos de fuerza, la frecuencia sí tiene respaldo positivo: intentar mantener 2 exposiciones/semana si el calendario lo permite.

**Incertidumbre.** 2016 y 2019 se contradicen porque difieren en estudios incluidos, criterios de equiparación y potencia; ambos incluyen mayormente jóvenes no avanzados. La superioridad de 2× en avanzados y en déficits calóricos no está resuelta [SV]. Para "recuperar" un día perdido, la inferencia de que 1× esa semana es aceptable es [X], no un hallazgo directo de los MA.

---

## 2. Full body vs split con poco tiempo; reparto del volumen en 2–3 días

**Hallazgo.** MA de 14 estudios (392 adultos): split y full body produjeron **cambios similares** en fuerza de press banca y tren inferior y en sección transversal de bíceps/tríceps/vasto lateral y masa magra, con volumen equiparado ([Ramos-Campo et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38595233/)). ECA en 50 mujeres no entrenadas: full body 2 días/semana vs split 4 días/semana (mismos ejercicios, mismas series y reps semanales) → **sin diferencias** en 1RM, salto, potencia ni masa muscular ([Pedersen et al., 2022](https://pubmed.ncbi.nlm.nih.gov/35568897/)).

**Mínimo efectivo y prioridades (RS narrativa).** Recomienda priorizar ejercicios **bilaterales multiarticulares** de recorrido completo y realizar como mínimo **1 empuje de piernas (sentadilla/prensa) + 1 tirón + 1 empuje de tren superior**; **≥4 series/semana por músculo** con 6–15 RM (15–40 reps si se va al fallo); el **volumen semanal importa más que la frecuencia**; las técnicas avanzadas (supersets, drop sets, rest-pause) reducen ~50% el tiempo manteniendo volumen, pero son más aptas para hipertrofia que para fuerza ([Iversen et al., 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).

**Dosis semanal de referencia.** 7 estudios en hombres jóvenes entrenados: 12–20 series/semana por grupo muscular como estándar razonable; sin ventaja del volumen alto sobre el moderado en cuádriceps y bíceps, sí en tríceps ([Baz-Valle et al., 2022](https://pubmed.ncbi.nlm.nih.gov/35291645/)). Los retornos decrecientes (Pelland 2026) y el mínimo de 4 series (Iversen 2021) acotan la ventana; para principiantes y semanas cortas, 6–10 series/músculo/semana es suficiente [X].

**Reparto sugerido (2–3 días):**

| Días/semana | Estructura | Series por músculo por sesión | Ejercicios por sesión | Series/músculo/semana | Nota |
|---|---|---|---|---|---|
| 2 | Full body A/B | 3–5 (mínimo 2) | 5–6 | 6–10 | Opción por defecto con poco tiempo; alternar énfasis A/B |
| 3 | Full body A/B/C o PPL | 2–4 | 5–6 | 6–12 | PPL si el usuario prefiere variedad o sesiones más cortas |
| 4 | Upper/Lower ×2 | 3–4 | 4–5 | 12–16 | Requiere 4 días reales de disponibilidad |
| 5–6 | Split por grupo | 3–4 | 4–6 | 15–20 | Solo si hay adherencia y tiempo; sin ventaja intrínseca frente a FB |

**Mínimo por sesión [X].** Con 2 exposiciones/semana, **2–3 series efectivas por músculo por sesión** es el piso práctico (≈4–6 semanales, cerca del mínimo de Iversen 2021). Con 1 serie/sesión solo se cubre el mínimo en principiantes o semanas de emergencia, y debe compensarse en otra sesión. Acumular >6–8 series directas del mismo músculo en una sola sesión tiene retorno marginal y costo alto de tiempo: repartir es más eficiente (extrapolación de los rendimientos decrecientes semanales de Pelland 2026) [X].

**Regla de selección.** Si el usuario entrena 2–3 días: full body con 1 compuesto por patrón (sentadilla/prensa, empuje horizontal, tirón horizontal/vertical, bisagra) + 1–2 accesorios; el split es una preferencia organizativa, no una ventaja fisiológica (Ramos-Campo 2024).

---

## 3. Redundancia de ejercicios: patrones de movimiento y ángulos

**El problema.** "Espalda" o "pecho" no son unidades de estímulo: lo son el **músculo + acción articular + plano/ángulo + longitud muscular + unilateral/bilateral + perfil de resistencia**. Ejercicios que comparten todos esos rasgos son redundantes aunque tengan nombres distintos.

**Evidencia de especificidad regional.**
- **Activación regional predice hipertrofia regional:** 12 semanas de extensión de codo multiarticular; la zona media del tríceps tuvo mayor activación en la sesión y mayor crecimiento que la proximal ([Wakahara et al., 2013](https://pubmed.ncbi.nlm.nih.gov/23657165/); muestra pequeña [OBS]).
- **Variar ejercicios cubre más sitios:** 9 semanas, 22 hombres desentrenados, mismos vs distintos ejercicios para el mismo grupo: el grupo que variaba creció en **todos** los sitios medidos (proximal/medio/distal de muslo y brazos); el grupo fijo no creció en 2 sitios (medio del muslo lateral y proximal de flexores de codo) ([Costa et al., 2021](https://pubmed.ncbi.nlm.nih.gov/33440446/)).
- **La selección cambia la región que crece:** sentadilla Smith vs extensión de rodilla con volumen e intensidad iguales → la extensión hizo crecer las 3 regiones del recto femoral; la sentadilla solo la central del vasto lateral ([Zabaleta-Korta et al., 2021](https://pubmed.ncbi.nlm.nih.gov/34743671/)). Curl inclinado vs predicador (longitud larga): el predicador aumentó el sitio distal del bíceps; el inclinado no mostró crecimiento significativo en ningún sitio, aunque **sin interacción grupo×región** (p = 0,367) → evidencia débil [ECA pequeño] ([Zabaleta-Korta et al., 2023](https://pubmed.ncbi.nlm.nih.gov/37559762/)).
- **El rango/longitud importa:** RS de 11 estudios: ROM completo o parcial en la porción inicial (longitud larga) produjo más hipertrofia en recto femoral, vasto lateral, bíceps/braquial distal, glúteo y aductores que el ROM parcial final; en tríceps, el ROM medio fue superior al completo ([Kassiano et al., 2023](https://pubmed.ncbi.nlm.nih.gov/36662126/)). En gemelos: la elevación a pierna recta produjo mayor hinchazón aguda (proxy de estímulo) de gastrocnemios; a pierna flexionada, del sóleo → **mismo "grupo", distinta articulación** ([Kassiano et al., 2023](https://pubmed.ncbi.nlm.nih.gov/37015022/)).
- **Variar de más no agrega hipertrofia:** 8 semanas, 21 entrenados, ejercicios y rangos de reps fijos vs aleatorizados sesión a sesión → misma mejora de 1RM y grosor muscular; el grupo variable mejoró la motivación intrínseca ([Baz-Valle et al., 2019](https://pubmed.ncbi.nlm.nih.gov/31881066/)).

**Síntesis accionable.** La variedad es un **seguro de cobertura regional**, no un multiplicador de crecimiento. Para hipertrofia general: cubrir los slots principales y mantener estables los básicos que se progresan; para un objetivo regional (p. ej. deltoides posterior, sóleo, cabeza larga del tríceps) elegir el ejercicio que lo estresa en longitud/plano adecuado. La especificidad de fuerza exige no rotar el básico con el que se mide el progreso [X].

**Ejemplo de detección ("5 de dorsal al mismo ángulo").** Con el catálogo de la app: Remo con Barra (tirón horizontal, bilateral), Remo Sentado en Polea (tirón horizontal, bilateral), Remo a un Brazo (tirón horizontal, unilateral) = **3 en el mismo bucket**; Jalón al Pecho y Dominadas = 2 en tirón vertical. Faltan: extensión de hombro (pull-over / jalón a brazo recto) y abducción horizontal de hombro / deltoides posterior (face pull ya existe, pero no un vuelo posterior). Con 5 ejercicios de espalda, la alerta sería "3 redundantes en tirón horizontal; falta cobertura de extensión de hombro" y la propuesta: reemplazar el tercer remo horizontal por jalón a brazo recto o remo unilateral con torso más inclinado, no agregar un sexto.

**Bucket de ángulo sugerido:** `(familiaDePatron, plano, sesgoDeLongitud, unilateral)`; el equipo y el perfil de resistencia se guardan aparte para la sustitución (§4). Dos ejercicios son redundantes si comparten familia + plano + sesgo de longitud y el mismo músculo primario. La variante unilateral no es redundante con la bilateral (distinto control/estabilidad) [X].

---

## 4. Criterios para sugerir un ejercicio sustituto y aprendizaje de sustituciones

**Qué preservar, en orden.**
1. **Mismo músculo primario** (si no, no sustituye: cambia el estímulo).
2. **Misma familia de patrón** (empuje horizontal, tirón vertical, etc.). Si no se puede, al menos la misma acción articular principal.
3. **Equipamiento realmente disponible** (el motivo más frecuente de sustitución).
4. **Perfil de resistencia y longitud similares:** cambiarlos cambia el énfasis regional ([Zabaleta-Korta 2021](https://pubmed.ncbi.nlm.nih.gov/34743671/); [2023](https://pubmed.ncbi.nlm.nih.gov/37559762/); [Kassiano 2023](https://pubmed.ncbi.nlm.nih.gov/36662126/)). Si el cambio de perfil es inevitable, avisar que el énfasis cambia, no bloquear.
5. **Sin contraindicación por dolor/lesión.** No hay ECAs sobre sustitución guiada por lesión [SV]: la relación selección de ejercicio–lesión es multifactorial (sobrecarga, técnica, cargas, recuperación) y las lesiones más comunes son hombro, codo, columna y rodilla ([Bonilla et al., 2022](https://pubmed.ncbi.nlm.nih.gov/36232010/)). El entrenamiento de fuerza reduce lesiones deportivas (RR 0,315) y el estiramiento aislado no protege ([Lauersen et al., 2014](https://pubmed.ncbi.nlm.nih.gov/24100287/)).
6. **Preferencia del usuario** como desempate: la variación mejora motivación sin costo de adaptación ([Baz-Valle 2019](https://pubmed.ncbi.nlm.nih.gov/31881066/)).

**Regla de dolor [X].** Dolor agudo/punzante → detener y sustituir por variante estable (máquina, agarre neutro, ROM medio inicialmente, sin fallo); dolor leve 2–3/10 que no empeora → permitir con carga reducida y RIR ≥3. Si el dolor persiste ≥2 sesiones, sugerir evaluación profesional; la app no diagnostica.

**Aprendizaje de sustituciones (diseño, no evidencia) [X].** Registrar cada sustitución con: ejercicio ocupado, candidato elegido, motivo (equipo/dolor/preferencia), resultado (series completadas, RIR, PR, dolor posterior, si volvió a elegirlo). Score tipo Beta con decaimiento: éxitos recientes pesan más, y la regla "mismo slot sustituido ≥3 de las últimas 4 veces" dispara la propuesta de **editar la rutina** (cambio permanente) en vez de seguir sugiriendo el mismo reemplazo. Nunca aprender por encima de restricciones duras (equipo no disponible, contraindicación).

**Evidencia disponible.** No hay estudios de "aprendizaje de sustituciones" en apps; el mecanismo se apoya en que la sustitución equivalente preserva volumen/patrón (los MA de frecuencia y split-full body muestran que la organización no cambia el resultado si el volumen se mantiene) ([Schoenfeld 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/); [Ramos-Campo 2024](https://pubmed.ncbi.nlm.nih.gov/38595233/)) y en que la variedad planificada no perjudica ([Costa 2021](https://pubmed.ncbi.nlm.nih.gov/33440446/); [Baz-Valle 2019](https://pubmed.ncbi.nlm.nih.gov/31881066/)). El resto es ingeniería [X]/[SV].

---

## 5. Redistribuir el volumen si se pierde un día

**Evidencia sobre espaciar sesiones.** La recomendación clásica de 48–72 h entre sesiones del mismo grupo aparece citada como norma sanitaria ([Yang et al., 2018](https://pubmed.ncbi.nlm.nih.gov/29967584/)); ese ECA comparó 3 días consecutivos (~24 h) vs no consecutivos (~48–72 h) durante 12 semanas con el mismo programa: **sin interacción** en fuerza ni composición corporal; ambos mejoraron. En 10 entrenados, dos días consecutivos de cuerpo completo elevaron fatiga y dolor residuales al inicio del día 2 pero **no empeoraron la recuperación** ni redujeron el torque voluntario ([Marshall et al., 2021](https://pubmed.ncbi.nlm.nih.gov/34350481/)). El dolor tardío sí reduce ROM, absorción de impactos y torque pico, y la recomendación clínica es bajar intensidad/duración 1–2 días o entrenar otros grupos ([Cheung et al., 2003](https://pubmed.ncbi.nlm.nih.gov/12617692/)); el daño muscular es mayor al inicio de un programa y se atenúa con las semanas ([Damas et al., 2016](https://pubmed.ncbi.nlm.nih.gov/27219125/)).

**Lectura [X].** Espaciar el mismo grupo ≥48 h es una **heurística de rendimiento y confort**, no una condición demostrada para la hipertrofia a largo plazo. Por eso: no programar el mismo grupo en días consecutivos como default; si el calendario lo fuerza, reducir volumen/RIR de la segunda exposición y priorizar compuestos.

**Reglas de redistribución.**
- Mover del día perdido los **compuestos** (o 1–2 series de cada uno) y descartar accesorios antes que duplicar todo.
- Tope por sesión: **+50% de series** respecto de la sesión normal, y **+2 series por músculo** (evita sesiones de 40 series).
- Tope semanal: mantener ≤20 series directas por músculo (aviso, no bloqueo) y ≥48 h entre exposiciones del mismo grupo cuando sea posible.
- Si no hay días compatibles, **aceptar 1×/semana** esa semana: con volumen equiparado la frecuencia no cambia hipertrofia ([Schoenfeld 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/)).
- No "recuperar" con dos sesiones del mismo grupo en 24 h ni con una sesión doble el mismo día; si la app detecta 2 sesiones que enfocan el mismo grupo en <48 h, marcar la segunda como "descarga parcial" (RIR ≥3, −30% series).

---

## 6. Deload: duración, frecuencia, volumen vs intensidad

**Definición de consenso (Delphi).** "Deloading es un período de estrés de entrenamiento reducido diseñado para mitigar la fatiga fisiológica y psicológica, promover la recuperación y mejorar la predisposición para el entrenamiento posterior" ([Bell et al., 2023](https://pubmed.ncbi.nlm.nih.gov/37730925/)). Los principios de diseño son consenso de expertos, no evidencia experimental.

**Práctica real (encuesta, 246 atletas de fuerza/físico).** Duración típica 6,4 ± 1,7 días, cada 5,6 ± 2,3 semanas; el volumen baja (menos reps y menos series), la **frecuencia se mantiene**, la carga y el esfuerzo bajan (más RIR) y se conservan los mismos ejercicios ([Rogerson et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38499934/)).

**Evidencia experimental (escasa y corta).**
- 1 semana **sin entrenar** a mitad de un programa de 9 semanas: sin diferencias en hipertrofia, resistencia local ni potencia, pero el grupo que siguió entrenando tuvo **más fuerza** isométrica y dinámica y mejor predisposición → la abstinencia total no es gratis ([Coleman et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38274324/)).
- Deload de volumen y frecuencia (1 sesión/semana × 2 series en semanas 4 y 8 vs 2 sesiones × 6–8 series): resultados **similares** en hipertrofia y 10RM en no entrenados ([Pancar et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41730991/)).

**Recomendación implementable [X].** 7 días; **volumen −40/−50%** (series y/o reps); **misma frecuencia y mismos ejercicios**; carga igual o −5/−10% (reducir intensidad es opcional: no hay evidencia de que sea necesaria [SV]); RIR objetivo ≥3. No usar abstinencia completa salvo viaje/lesión. Frecuencia: cada **4–6 semanas** o disparado por rendimiento (2 sesiones falladas, 3 sin PR, RIR ≤1 con reps cayendo, dolor persistente; ver regla R3 de [02](02-ciencia-sobrecarga.md)); el calendario fijo no ha demostrado ser superior [SV]. Un mal día aislado no justifica deload.

**Incertidumbre.** No hay ECAs que comparen protocolos de deload entre sí ni que definan cuándo hacerlo; los estudios son cortos, con muestras chicas y en no entrenados o entrenados jóvenes. La reducción de intensidad como parte del deload es práctica de entrenadores ([Rogerson 2024](https://pubmed.ncbi.nlm.nih.gov/38499934/)) sin ensayo que la aísle [SV].

---

## 7. Calentamiento: series de aproximación y calentamiento general

**Calentamiento general.** MA de 32 estudios: el calentamiento mejoró el rendimiento en 79% de los criterios evaluados, con poca evidencia de perjuicio ([Fradkin et al., 2010](https://pubmed.ncbi.nlm.nih.gov/19996770/)). En 13 entrenados, **general + específico** superó al específico solo en 1RM de prensa (+8,4%; p = 0,002) ([Abad et al., 2011](https://pubmed.ncbi.nlm.nih.gov/21544000/)). La intensidad/duración importa: 15 min de baja intensidad (40% VO2máx) fue mejor para 1RM de prensa que 15 min a intensidad moderada (que **bajó** ~4%) ([Barroso et al., 2013](https://pubmed.ncbi.nlm.nih.gov/22692116/)). Con poco tiempo, restringir el calentamiento a lo específico del ejercicio ([Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).

**Series de aproximación (específicas).** 15 hombres entrenados compararon rampas de 40%/15 reps, 60%/10 reps y 80%/5 reps del 10RM: la condición **80%** produjo mayor volumen total de entrenamiento que 60% y 40%, y mejor rendimiento en press banca; conclusión: calentar cada ejercicio al **80% de la carga inicial de trabajo** ([Viveiros et al., 2024](https://pubmed.ncbi.nlm.nih.gov/39593476/)). En 40 entrenados, 2×6 con 40% y 80% de la carga de entrenamiento optimizó banca y 6×80% optimizó sentadilla; "pocas reps con cargas bajas no alcanza" ([Ribeiro et al., 2020](https://pubmed.ncbi.nlm.nih.gov/32971729/)).

**Lesiones.** Un programa de calentamiento estructurado redujo lesiones totales (RR 0,68; IC 0,48–0,98), por sobreuso (0,47) y graves (0,55) en futbolistas juveniles; el objetivo primario (extremidad inferior) no alcanzó significación (0,71; 0,49–1,03) ([Soligard et al., 2008](https://pubmed.ncbi.nlm.nih.gov/19066253/)). El entrenamiento de fuerza reduce lesiones deportivas (RR 0,315; IC 0,207–0,480) y el estiramiento aislado no (RR 0,963) ([Lauersen et al., 2014](https://pubmed.ncbi.nlm.nih.gov/24100287/)). **No hay ECAs de series de aproximación y prevención de lesiones en sala de pesas** [SV]; la recomendación es práctica.

**Regla de calentamiento por % del peso de trabajo [X, anclada en Viveiros/Ribeiro/Abad].**

| Momento | Serie | % del peso de trabajo | Reps | RIR mínimo | Nota |
|---|---|---|---|---|---|
| General (opcional, 1ª vez) | 1 | — | 5–10 min | — | Cardio/movilidad de baja intensidad; no fatigar |
| 1er compuesto de la sesión | 1 | 40–50% | 8–10 | 4 | Barra vacía incluida si aplica |
| | 2 | 65–70% | 4–5 | 4 | — |
| | 3 | 82–85% | 2–3 | 4 | Acercarse al peso de trabajo |
| Compuesto posterior (patrón distinto) | 1–2 | 50–60% y 80% | 5 y 2 | 4 | 2 series si el peso es >70% del máximo del día |
| Aislado (primero del grupo) | 1 | 50–60% | 8–10 | 4 | Única serie de aproximación |
| Mismo patrón ya calentado | 0 | — | — | — | No repetir rampa si ya se hicieron ≥2 series de trabajo del patrón |

**Guardarraíles.** Las series de aproximación **no cuentan** como volumen de trabajo (coherente con `SetType.WARMUP/FEEDER` y con `VolumeCalculator`, que las excluye). Máximo 4 series de rampa por ejercicio; nunca acercarse al fallo en una aproximación; si el usuario ya hizo trabajo del mismo patrón, saltar la rampa o dejar 1 serie al 60%. Si el peso de trabajo es bajo (<25 kg en aislados), 1 serie de rampa alcanza [X].

---

## 8. Flujo "falté un día": tres opciones de ajuste

**Diseño.** Entradas: día de la falta, rutina/grupo activo, sesiones completadas, días abiertos restantes y su separación, músculos afectados y su volumen ya acumulado, tiempo disponible por sesión. La app ya calcula el estado (`AdaptiveScheduler`: `missedSlots`, `remainingOpenDaysCount`, `deficitSessionsCount`, `availableOpenDates`); estas opciones lo traducen en plan.

**Opción (a) — Frecuencia 2 con full body.** Convertir los días restantes en sesiones full body que incluyan los grupos perdidos, repartiendo el volumen del día perdido (tope +50% por sesión, +2 series/músculo). Supuestos: **≥2 días disponibles** (idealmente no consecutivos), sin déficit imposible de cubrir, sesiones de 60–75 min, equipo habitual. Cuándo: usuario con 3–5 días/semana de disponibilidad, objetivo hipertrofia/fuerza, faltó 1 sesión a mitad de semana. Evidencia: full body equivale a split con volumen equiparado y 2 días/semana de FB igualó a 4 de split ([Ramos-Campo 2024](https://pubmed.ncbi.nlm.nih.gov/38595233/); [Pedersen 2022](https://pubmed.ncbi.nlm.nih.gov/35568897/)). Costo: sesiones más largas; si los días restantes son consecutivos, reducir 30% el volumen del segundo.

**Opción (b) — Full body corto.** Una sola sesión de 30–50 min con 3–5 compuestos (prensa/sentadilla, empuje horizontal, tirón, opcional bisagra/core), 3–4 series, RIR 2–3, supersets de antagonistas. Supuestos: **1 día abierto** o tiempo limitado; prioridad en cubrir los patrones del día perdido, no en igualar series. Cuándo: usuario con agenda irregular, falta de tiempo o fatiga alta. Evidencia: mínimo 1 empuje de piernas + 1 tirón + 1 empuje; supersets/drop sets/rest-pause reducen ~50% el tiempo manteniendo volumen ([Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)). Costo: volumen semanal queda por debajo del objetivo; aceptable una semana.

**Opción (c) — Frecuencia 1 con más volumen.** No reprogramar la sesión perdida; mantener 1 exposición/semana de esos músculos y, si la próxima sesión está a ≥48 h, sumar 1–2 series a los ejercicios de los grupos afectados. Supuestos: **≤1 día abierto** o déficit imposible de cubrir, o el grupo ya acumuló ≥10–12 series esa semana. Cuándo: sábado/domingo sin días disponibles, viaje, semana con 2 faltas, o cuando duplicar generaría dos sesiones del mismo grupo en <48 h. Evidencia: con volumen equiparado, 1× vs 2× no difiere en hipertrofia ([Schoenfeld 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/)); para fuerza la frecuencia sí aporta, así que en objetivos de fuerza preferir (a)/(b) si hay días ([Pelland 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)). Costo: se pierde el efecto de distribución y parte del volumen; es la opción con menor riesgo de lesión/fatiga.

**Árbol de decisión [X].** Ver regla R5 en "Reglas implementables".

**Prohibiciones.** No duplicar el mismo grupo en 24 h; no superar +50% de series por sesión; no convertir el día perdido en una sesión de 2 h; no sacrificar el calentamiento para "meter todo".

---

## 9. Selección de ejercicios con poco tiempo: compuestos primero

**Hallazgo.** La RS de orden de ejercicios concluye: el orden afecta el rendimiento de reps (el ejercicio ubicado primero acumula más volumen, independientemente de la masa muscular implicada), la fuerza crónica se favorece en el primer ejercicio de la secuencia y la pre-exhaustación no aumenta el reclutamiento de los grandes grupos; recomienda ordenar por **prioridad del objetivo** ([Simão et al., 2012](https://pubmed.ncbi.nlm.nih.gov/22292516/)). La RS de eficiencia recomienda priorizar **bilaterales multiarticulares de recorrido completo** y cumplir el mínimo de 1 empuje de piernas + 1 tirón + 1 empuje, con 4+ series/músculo/semana ([Iversen et al., 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).

**Implicancia.** Con 30–60 min: 3–4 compuestos (1 por patrón) + 1 accesorio; los aislados se descartan primero; el básico prioritario va **primero**; con supersets de antagonistas se gana densidad. No hay ECA de "solo compuestos vs compuestos+aislados" con volumen equiparado [SV]: la regla es inferencia de orden + tiempo [X].

---

## 10. Otras reglas de "programación inteligente" automatizables

- **Cobertura por sesión:** toda sesión full body debe tener al menos empuje de rodilla/cadera + empuje horizontal/vertical + tirón horizontal/vertical; marcar como "incompleta" si falta un patrón ([Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).
- **Frecuencia mínima:** si un músculo acumula ≥10 series/semana, intentar 2 exposiciones; por debajo de ~6, 1 exposición es aceptable esa semana ([Schoenfeld 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/); 02 §4).
- **Densidad temporal:** estimar duración = Σ(series × (tiempo de serie + descanso)); si excede el tiempo del usuario, recortar accesorios y no compuestos ([Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).
- **Orden por prioridad:** el ejercicio del objetivo principal primero ([Simão 2012](https://pubmed.ncbi.nlm.nih.gov/22292516/)); el resto, compuesto→aislado.
- **Rotación planificada:** cambiar como máximo 1 ejercicio por bloque de 6–8 semanas; no aleatorizar sesión a sesión ([Baz-Valle 2019](https://pubmed.ncbi.nlm.nih.gov/31881066/)).
- **Dolor:** 2 sesiones con dolor en el mismo ejercicio → sugerir sustitución y bajar RIR; no diagnosticar ([Bonilla 2022](https://pubmed.ncbi.nlm.nih.gov/36232010/)) [X].
- **Equipo faltante/viaje:** activar "modo mínimo": 2 sesiones/semana full body con peso corporal/bandas, 2–4 series por patrón; el entrenamiento de dosis mínima mejora fuerza/función ([Fyfe et al., 2022](https://pubmed.ncbi.nlm.nih.gov/34822137/)) — no cuenta como semana completa de hipertrofia [SV].
- **Sesión abandonada:** si el usuario corta a mitad, priorizar 1 serie por patrón antes de salir; no disparar deload por una sesión incompleta (02 §6).
- **Deload y calentamiento:** ver §6, §7 y reglas R6/R7.
- **Guardarraíles de volumen y descanso:** remitir a 02 §4 y §9 (dosis, series directas/indirectas, descansos 60–180 s según ejercicio y nivel).

---

## Tabla: patrón de movimiento → músculos → ejercicios genéricos

| Slot | Acción/patrón | Músculos primarios | Secundarios | Ejemplos genéricos | Qué cubre |
|---|---|---|---|---|---|
| PUSH_H | Empuje horizontal (plano) | Pectoral mayor, deltoides anterior | Tríceps, serrato | Press banca, press plano mancuernas/máquina, flexiones | Pecho medio; base de empuje |
| PUSH_H_INC | Empuje horizontal inclinado | Pectoral clavicular, deltoides anterior | Tríceps | Press inclinado, press inclinado máquina | Pecho superior, longitud larga |
| PUSH_V | Empuje vertical | Deltoides anterior/lateral, tríceps | Pectoral superior, core | Press militar, press hombros mancuernas/máquina | Hombro; transferencia a básicos |
| PULL_H | Tirón horizontal | Dorsal ancho, romboides, trapecio medio | Bíceps, deltoides posterior | Remo con barra, remo polea, remo unilateral | Espalda media; postura |
| PULL_V | Tirón vertical | Dorsal ancho, redondo mayor | Bíceps, teres | Jalón al pecho, dominadas, jalón unilateral | Dorsal ancho; longitud larga |
| SH_EXT | Extensión de hombro / pull-over | Dorsal ancho, redondo mayor | Tríceps (cabeza larga), core | Pull-over, jalón a brazo recto | Ángulo que suelen omitir los remos |
| SH_ABD | Abducción de hombro | Deltoides medio | Supraespinoso, trapecio | Vuelos laterales polea/mancuerna | Hombro lateral |
| SH_HABD | Abducción horizontal (deltoides posterior) | Deltoides posterior, romboides | Trapecio medio, rotadores externos | Face pull, vuelo posterior, remo alto | Deltoides posterior; salud de hombro |
| ELBOW_FLEX_SUP | Flexión de codo supinada | Bíceps braquial | Braquial, braquiorradial | Curl barra/mancuernas, curl predicador, curl inclinado | Bíceps; longitud larga en inclinado/predicador |
| ELBOW_FLEX_NEU | Flexión de codo neutra/pronada | Braquial, braquiorradial | Bíceps | Curl martillo, curl invertido, curl cuerda | Braquial/antebrazo |
| ELBOW_EXT_OVER | Extensión de codo sobre cabeza | Tríceps (cabeza larga) | — | Extensión sobre cabeza polea/mancuerna, press francés | Cabeza larga en longitud larga |
| ELBOW_EXT_PUSH | Extensión de codo con brazos al costado | Tríceps (lateral/medial) | — | Extensión en polea, fondos, press cerrado | Tríceps; énfasis lateral |
| KNEE_PUSH | Empuje de rodilla | Cuádriceps, glúteo mayor | Aductores, core | Sentadilla, prensa, sentadilla búlgara, zancadas | Base de piernas |
| KNEE_EXT | Extensión de rodilla (aislado) | Cuádriceps (todas las porciones) | — | Extensión de cuádriceps | Complemento/énfasis vastos |
| HIP_HINGE | Bisagra de cadera | Isquios, glúteo mayor, erectores | Aductores, dorsal | Peso muerto, peso muerto rumano, buenos días | Cadena posterior; longitud larga de isquios |
| HIP_EXT | Extensión de cadera con rodilla flexionada | Glúteo mayor, isquios | Aductores | Hip thrust, puente glúteo, patada de glúteo | Glúteo en acortamiento |
| KNEE_FLEX | Flexión de rodilla | Isquios | Gastrocnemio, poplíteo | Curl femoral tumbado/sentado, curl nórdico | Isquios; cadera extendida vs flexionada cambia énfasis |
| PLANTARFLEX | Flexión plantar | Gastrocnemios | Sóleo, tibial posterior | Elevación de gemelos de pie | Rodilla extendida → gastrocnemios |
| PLANTARFLEX_SEAT | Flexión plantar con rodilla flexionada | Sóleo | Gastrocnemio | Elevación sentado | Rodilla flexionada → sóleo |
| CORE_EXT | Anti-extensión | Recto abdominal, transverso | Oblicuos, glúteo | Plancha, plancha con carga, ab wheel | Core anterior sin flexión |
| CORE_FLEX | Flexión de tronco | Recto abdominal | Oblicuos | Crunch en polea, elevación de piernas colgado | Core con flexión |
| CORE_ROT | Anti-rotación / rotación | Oblicuos, transverso | Cuadrado lumbar | Pallof press, leñador en polea, rotación con banda | Core lateral/rotacional |

**Lectura de la tabla.** Los slots marcados como "lo que los remos suelen omitir" (SH_EXT, SH_HABD, ELBOW_EXT_OVER, PLANTARFLEX_SEAT, KNEE_FLEX con cadera flexionada, CORE_ROT) son los candidatos naturales cuando la app detecta redundancia: no hace falta un ejercicio nuevo por músculo, sino cubrir el slot ausente con el que esté disponible.

---

## Reglas implementables

> Requisito de datos: para R1–R4 el catálogo necesita, por ejercicio, `slot` (tabla anterior), `longitud` (LARGA/MEDIA/CORTA), `unilateral`, `perfil` (ascendente/descendente/campana), `equipo`, `músculosPrimarios`, `secundarios`, `contraindicaciones` (p. ej. hombro doloroso, rodilla) y `nivelTécnico`. Es un dato de catálogo, no una estimación en runtime.

### R1. Fingerprint y bucket de patrón/ángulo

```
data class Fingerprint(
    slot: Slot,                    // PUSH_H, PULL_V, KNEE_PUSH, ...
    plano: Plano,                  // HORIZONTAL, VERTICAL, OBLICUO, SAGITAL, FRONTAL, TRANSVERSO
    longitud: Longitud,            // LARGA, MEDIA, CORTA (sesgo del estímulo)
    unilateral: Boolean,
    perfil: Perfil,                // ASCENDENTE, DESCENDENTE, CAMPANA
    musculoPrimario: Set<MuscleGroup>
)

fun bucket(e: ExerciseEntity): Bucket =
    Bucket(e.slot, e.plano, e.longitud, unilateral = e.unilateral, perfil = e.perfil)
// Dos ejercicios son redundantes si bucket(a) == bucket(b) y comparten al menos un músculo
// primario. Unilateral y bilateral NO son redundantes entre sí: van a buckets distintos.
```

### R2. Detección de redundancia

```
fun detectarRedundancia(rutina: Routine): List<Alerta> {
    val alertas = mutableListOf<Alerta>()
    for (m in rutina.musculosPrimarios()) {
        val ejercicios = rutina.ejerciciosConPrimario(m)
        val porBucket = ejercicios.groupBy { bucket(it) }
        for ((b, grupo) in porBucket) {
            if (grupo.size >= 3) alertas += Alerta(
                tipo = REDUNDANTE, musculo = m, bucket = b, ejercicios = grupo,
                mensaje = "${grupo.size} ejercicios de ${m.labelEs} en el mismo patrón/ángulo; " +
                          "probable redundancia (no agrega cobertura)"
            )
        }
        // El slot faltante NO es "rutina incompleta": sólo se sugiere cuando hay redundancia
        // real (>=2 ejercicios en el mismo bucket); cambiar uno mejora cobertura sin sumar volumen.
        // Sin redundancia, el faltante queda como dato del panel informativo, sin alerta.
        val hayRedundancia = porBucket.any { it.value.size >= 2 }
        val cubiertos = porBucket.keys.map { it.slot }.toSet()
        val faltantes = SLOTS_ESPERADOS[m].orEmpty() - cubiertos
        if (faltantes.isNotEmpty() && hayRedundancia) alertas += Alerta(
            tipo = FALTANTE, musculo = m, slotsFaltantes = faltantes,
            ejercicios = porBucket.values.first { it.size >= 2 },
            mensaje = "Cubrís ${m.labelEs} con poco ángulo: " +
                      faltantes.joinToString { it.labelEs }
        )
    }
    return alertas
}
// SLOTS_ESPERADOS = guía informativa [X], no requisito de rutina completa:
// pectoral = {PUSH_H, PUSH_H_INC}; dorsal = {PULL_V, PULL_H};   // SH_EXT es opcional: el tirón
// vertical ya entrena extensión/aducción de hombro; no alertar por su ausencia.
// hombro = {PUSH_V, SH_ABD, SH_HABD}; bíceps = {ELBOW_FLEX_SUP, ELBOW_FLEX_NEU};
// tríceps = {ELBOW_EXT_OVER, ELBOW_EXT_PUSH}; cuádriceps = {KNEE_PUSH, KNEE_EXT};
// isquios = {HIP_HINGE, KNEE_FLEX}; glúteo = {HIP_HINGE, HIP_EXT};
// gemelo = {PLANTARFLEX} (no exigir PLANTARFLEX_SEAT: el gemelo de pie hipertrofia
// gastrocnemio y también sóleo de forma comparable, Kassiano 2023);
// core = {CORE_EXT, CORE_FLEX}.
```

**Heurística de severidad:** ≥3 en el mismo bucket → alerta; 2 en el mismo bucket + faltantes → sugerencia suave (sólo si cambiar uno no baja el volumen); redundancia de aislados idénticos (2 curls iguales) → reemplazar por slot faltante. **Sin redundancia no hay alerta de "faltante"**: como máximo un panel informativo pasivo. No alertar compuesto + aislado del mismo patrón cuando el usuario busca énfasis (press + cruces) [X].

### R3. Sugerir el ejercicio faltante

```
fun sugerirFaltante(alertas: List<Alerta>, catalogo: List<ExerciseEntity>,
                    equipoUsuario: Set<Equipment>, lesiones: Set<Contraindicacion>,
                    yaEnRutina: Set<Long>): List<Sugerencia> {
    val out = mutableListOf<Sugerencia>()
    for (a in alertas.filter { it.tipo == FALTANTE }) {
        val candidatos = catalogo.filter { ex ->
            ex.slot in a.slotsFaltantes &&
            ex.musculoPrimario.contains(a.musculo) &&
            (ex.equipo in equipoUsuario || ex.equipo == PESO_CORPORAL) &&
            lesiones.none { ex.contraindicaciones.contains(it) } &&
            ex.id !in yaEnRutina
        }
        // Prioridad: compuesto > aislado; menor nivel técnico; preferencia histórica
        val mejor = candidatos.minWithOrNull(
            compareBy({ if (esCompuesto(it)) 0 else 1 },
                      { nivelTecnico(it) },
                      { -frecuenciaUso(usuario, it) })
        )
        if (mejor != null) out += Sugerencia(
            // R2 ahora también llena alerta.ejercicios en FALTANTE (con el grupo redundante).
            reemplazaA = a.ejercicios.filter { esAislado(it) }.firstOrNull()
                         ?: a.ejercicios.lastOrNull(),
            propuesto = mejor,
            motivo = "Cubre ${mejor.slot.labelEs} para ${a.musculo.labelEs}, que hoy no tiene estímulo"
        )
    }
    return out.take(3)   // máximo 3 sugerencias por sesión para no sobrecargar la UI
}
```

**Ejemplo esperado:** 5 de dorsal → alerta "3 en PULL_H" + "falta SH_EXT"; sugerencia "cambiar el 3.er remo horizontal por Jalón a Brazo Recto (polea)" o "Pull-over (mancuerna)". Si falta SH_HABD en hombros, propone Face Pull (ya en catálogo) antes que un ejercicio nuevo.

### R4. Ranking de sustitutos y aprendizaje

```
fun rankSustitutos(ocupado: ExerciseEntity, catalogo: List<ExerciseEntity>,
                   equipo: Set<Equipment>, lesiones: Set<Contraindicacion>,
                   historial: List<Sustitucion>): List<Candidato> =
    catalogo.asSequence()
        .filter { it.id != ocupado.id }
        .filter { it.musculoPrimario.intersect(ocupado.musculoPrimario).isNotEmpty() }   // hard
        .filter { it.equipo in equipo || it.equipo == PESO_CORPORAL }                    // hard
        .filter { lesiones.none { l -> it.contraindicaciones.contains(l) } }             // hard
        .map { c ->
            var score = 0.0
            if (c.slot == ocupado.slot) score += 40.0                 // mismo patrón
            if (c.longitud == ocupado.longitud) score += 20.0         // mismo énfasis regional
            if (c.perfil == ocupado.perfil) score += 10.0
            if (c.unilateral == ocupado.unilateral) score += 5.0
            if (ocupado.slot == KNEE_PUSH && esCompuesto(ocupado) && !esCompuesto(c))
                score -= 30.0                                          // no degradar compuesto a aislado
            score += 15.0 * aprendizaje(c, ocupado, historial)        // 0..1
            Candidato(c, score)
        }
        .sortedByDescending { it.score }
        .take(6)

fun aprendizaje(c: ExerciseEntity, ocupado: ExerciseEntity,
                historial: List<Sustitucion>): Double {          // [X] diseño, no evidencia
    val h = historial.filter { it.ocupadoId == ocupado.id && it.elegidoId == c.id }
    val exito = h.count { it.seriesCompletas && it.dolorPosterior == null } + 1.0
    val total = h.size + 2.0
    val beta = exito / total
    val recientes = h.count { it.diasAtras() <= 90 }
    return beta * 0.7 + min(1.0, recientes / 4.0) * 0.3
}

fun registrarSustitucion(ocupado: ExerciseEntity, elegido: ExerciseEntity,
                         motivo: Motivo, resultado: Resultado) {
    guardar(Sustitucion(ocupado.id, elegido.id, motivo, resultado, fecha = hoy))
    val ultimas = historial.ultimas(4).filter { it.ocupadoSlot == ocupado.slot }
    if (ultimas.count { it.elegidoId == elegido.id } >= 3)
        proponerEditarRutina(ocupado.id -> elegido.id)   // cambio permanente sugerido, no automático
}
```

### R5. Flujo de día perdido (3 opciones)

```
enum class TipoOpcion { A, B, C }

data class Opcion(
    val tipo: TipoOpcion,
    val dias: List<LocalDate>,
    val seriesExtra: Map<MuscleGroup, Int>,
    val requiereTiempoMin: Int,
    val supuestos: List<String>
)

fun planDiaPerdido(sem: ScheduleEvaluation, grupo: RoutineGroupWithSlots,
                   prefs: UserPreferences, historial: List<WorkoutWithSets>): List<Opcion> {
    val afectados = sem.missedSlots.flatMap { musculosDe(it.routineId) }.toSet()
    val dias = sem.availableOpenDates
    val yaEstaSemana = historial.deEstaSemana().seriesPorMusculo()   // directas + 0.5 * indirectas
    val tiempo = prefs.duracionSesionMin

    val opcionA = if (dias.size >= 2 && tiempo >= 60 && sem.deficitSessionsCount == 0)
        Opcion(A, dias,
               seriesExtra = repartir(afectados, topePorSesion = 0.50, topePorMusculo = 2),
               requiereTiempoMin = 60,
               supuestos = listOf("FB equivale a split con volumen equiparado",
                                  "días no consecutivos o -30% de volumen el segundo"))
    else null

    val opcionB = if (dias.size >= 1)
        Opcion(B, listOf(dias.first()), seriesExtra = emptyMap(), requiereTiempoMin = 30,
               supuestos = listOf("3-5 compuestos", "RIR 2-3", "supersets",
                                  "acepta volumen parcial esta semana"))
    else null

    val opcionC = if (dias.size <= 1 || sem.deficitSessionsCount > 0 ||
                      afectados.all { (yaEstaSemana[it] ?: 0.0) >= 10.0 })
        // C no reasigna sesiones: agrega +1/+2 series por músculo afectado a las próximas
        // sesiones de ese mismo músculo. El tope de sesión NO puede ser 0 o no agrega nada.
        Opcion(C, emptyList(),
               seriesExtra = repartir(afectados, topePorSesion = 0.25, topePorMusculo = 2,
                                      destino = PROXIMAS_SESIONES_DEL_MUSCULO),
               requiereTiempoMin = 0,
               supuestos = listOf("1 exposición/semana alcanza con volumen equiparado",
                                  "solo priorizar A/B si el objetivo es fuerza"))
    else null

    return listOfNotNull(opcionA, opcionB, opcionC).sortedBy { it.tipo.ordinal }
}
// repartir(): mueve como máximo +50% de series de la sesión (C usa 25%) y +2 series por músculo;
// en A/B el destino son las sesiones abiertas, en C las próximas sesiones de ese músculo;
// nunca programa el mismo músculo en dos fechas con <48 h de separación;
// si no entra, descarta accesorios antes que compuestos.
```

**Presentación:** mostrar las 3 opciones con una recomendación (la primera que cumpla supuestos) y 1 línea de costo ("pierdes ~6 series de espalda esta semana" / "la sesión del jueves pasa de 60 a 80 min"). Nunca decidir en silencio.

### R6. Calentamiento por % del peso de trabajo

```
fun seriesDeCalentamiento(pesoObjetivoKg: Double, ejercicio: ExerciseEntity,
                          esPrimerEjercicio: Boolean,
                          yaCalentoPatron: Boolean): List<SerieCalentamiento> {
    if (yaCalentoPatron) return emptyList()
    val p = pesoObjetivoKg
    val out = mutableListOf<SerieCalentamiento>()
    if (esPrimerEjercicio && prefs.calentamientoGeneral)
        out += SerieCalentamiento(pesoKg = 0.0, reps = 0, tipo = GENERAL)   // 5-10 min cardio/movilidad
    val piso = pesoMinimoDelEquipo(ejercicio)      // barra vacía o la mancuerna más liviana
    val inc  = incrementoMinimo(equipamiento(ejercicio))
    val rampa = if (esCompuesto(ejercicio)) listOf(0.45 to 8, 0.70 to 5, 0.85 to 3)
                else                        listOf(0.55 to 8)
    for ((pct, reps) in rampa) {
        val kg = redondear(p * pct, inc)
        if (kg >= piso && out.none { it.tipo == LEVANTAMIENTO && it.pesoKg == kg })
            out += SerieCalentamiento(kg, reps = reps, rirMin = 4)
    }
    return out.take(4)     // máximo 4 series; deduplicadas por peso y nunca bajo el piso del equipo
}
// Ejemplo con 30 kg en banca y escalón de 2,5 kg: piso = 20 kg (barra); 45% = 13,5 se clampa a 20;
// 70% = 21 -> 20 (se repite y se descarta); 85% = 25,5 -> 25. Resultado: 20x8 y 25x3.
// Nunca inventar un peso que no existe en el equipo.
// No contar como volumen de trabajo (SetType.WARMUP/FEEDER ya se excluyen en VolumeCalculator).
```

### R7. Deload

```
fun deloadPorRendimiento(historial: List<WorkoutWithSets>): Deload? =
    if (criteriosEstancamiento(historial) >= 2)   // 2+ criterios, igual que 02 R3
        Deload(dias = 7, factorSeries = 0.5, factorCarga = 1.0, rirObjetivo = 3,
               mantenerFrecuencia = true, mantenerEjercicios = true)
    else null
// Un criterio aislado NO alcanza ("3 sesiones sin PR" en un accesorio es normal).
// Estancamiento local de UN ejercicio no es deload global: lo maneja 02 R2 (-5% tras 2 fallos).
// No abstinencia completa salvo viaje/lesión (Coleman 2024 pierde fuerza).
// Máximo 1 deload cada 4 semanas; el calendario fijo no está respaldado [SV].
```

### R8. Sesión corta y orden

```
fun sesionCorta(minutos: Int, rutina: Routine, objetivo: GoalType): List<RoutineExercise> {
    val compuestos = rutina.ejercicios.filter { esCompuesto(it) }
        .sortedByDescending { prioridadObjetivo(it, objetivo) }   // el prioritario primero
    val cap = when { minutos < 30 -> 3; minutos < 45 -> 4; else -> 5 }
    val elegidos = (compuestos + rutina.accesorios)
        .distinctBy { it.slot }                                  // no repetir patrón si falta tiempo
        .take(cap)
    return elegidos
}
// Si el usuario abandona a mitad: registrar y ofrecer "1 serie por patrón pendiente" antes de salir.
```

---

## Incertidumbre y límites

- **Frecuencia:** 2016 y 2019 se contradicen por criterios y estudios; "2×/semana es superior" no es firme en avanzados, déficit calórico ni adultos mayores [SV]. Presentar 2× como recomendación operativa, no obligación.
- **Redundancia y ángulos:** estudios de hipertrofia regional pocos, chicos, a menudo en no entrenados y con ecografía; la taxonomía de slots es una extrapolación razonada [X] de que el estímulo es específico (Wakahara 2013; Zabaleta-Korta 2021/2023; Kassiano 2023), no una taxonomía validada.
- **Sustituciones:** sin evidencia de sustituciones dinámicas guiadas por app; ranking y aprendizaje son diseño [X]/[SV]; la relación ejercicio–lesión es multifactorial y no permite reglas causales ([Bonilla 2022](https://pubmed.ncbi.nlm.nih.gov/36232010/)).
- **Día perdido:** la aceptación de 1×/semana se apoya en equivalencia con volumen equiparado (Schoenfeld 2019), pero no hay estudios de "semana con sesión perdida"; topes +50%/+2 series son heurísticas de seguridad [X].
- **48–72 h:** Yang 2018 no halló perjuicio de días consecutivos; presentar la ventana como espaciado preferido por rendimiento/confort, no como ley ([Cheung 2003](https://pubmed.ncbi.nlm.nih.gov/12617692/); [Marshall 2021](https://pubmed.ncbi.nlm.nih.gov/34350481/)).
- **Deload:** sin ECAs de protocolos ni de momento; datos cortos y en no entrenados; los números de la encuesta son práctica, no efectividad probada ([Rogerson 2024](https://pubmed.ncbi.nlm.nih.gov/38499934/)).
- **Calentamiento:** el % exacto de cada aproximación no está validado; el ancla es que una rampa hasta ~80% del peso de trabajo mejora el rendimiento ([Viveiros 2024](https://pubmed.ncbi.nlm.nih.gov/39593476/); [Ribeiro 2020](https://pubmed.ncbi.nlm.nih.gov/32971729/)). La prevención de lesiones con aproximaciones en sala no tiene ECA [SV]; los datos de lesiones son de calentamientos estructurados en deportes ([Soligard 2008](https://pubmed.ncbi.nlm.nih.gov/19066253/); [Lauersen 2014](https://pubmed.ncbi.nlm.nih.gov/24100287/)).
- **Poco tiempo / compuestos primero:** no hay ECA "solo compuestos vs mixto" con volumen equiparado; se apoya en orden de ejercicios ([Simão 2012](https://pubmed.ncbi.nlm.nih.gov/22292516/)) y en la RS de eficiencia ([Iversen 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/)).
- **Corrección de citas del pedido:** no se halló una revisión de Baz-Valle 2022 sobre selección/variación (los trabajos verificables son [Baz-Valle 2019, ECA de variación](https://pubmed.ncbi.nlm.nih.gov/31881066/) y [Baz-Valle 2022, volumen](https://pubmed.ncbi.nlm.nih.gov/35291645/)); de Kassiano 2023 se citan la RS de ROM ([2023](https://pubmed.ncbi.nlm.nih.gov/36662126/)) y los estudios de gemelo ([2023a](https://pubmed.ncbi.nlm.nih.gov/37015022/); [2023b](https://pubmed.ncbi.nlm.nih.gov/37015016/)), relevantes para ángulos/longitudes. No se halló una revisión de Kassiano 2023 específica sobre variación [SV].
- **Poblaciones y fecha de corte:** mayoría hombres jóvenes entrenados o desentrenados; generalización limitada a principiantes, mujeres, adultos mayores y personas con lesiones. Búsqueda al 2026-11-28; los MA 2026 pueden tener correcciones posteriores.

---

## Referencias

Cada entrada remite a PubMed (verificado 2026-11-28); el título completo figura en el texto o en la ficha del enlace.

1. Schoenfeld et al., 2016, *Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/27102172/) · 2. Schoenfeld et al., 2019, *J Sports Sci* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/30558493/)
3. Pelland et al., 2026, *Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/41343037/) · 4. Ramos-Campo et al., 2024, *J Strength Cond Res* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/38595233/)
5. Pedersen et al., 2022, *BMC Sports Sci Med Rehabil* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/35568897/) · 6. Iversen et al., 2021, *Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/34125411/)
7. Baz-Valle et al., 2022, *J Hum Kinet* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/35291645/) · 8. Baz-Valle et al., 2019, *PLoS One* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/31881066/)
9. Costa et al., 2021, *Int J Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/33440446/) · 10. Zabaleta-Korta et al., 2021, *J Sports Sci* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/34743671/)
11. Zabaleta-Korta et al., 2023, *J Hum Kinet* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/37559762/) · 12. Kassiano et al., 2023, *J Strength Cond Res* (ROM) — [PubMed](https://pubmed.ncbi.nlm.nih.gov/36662126/)
13. Kassiano et al., 2023, *J Strength Cond Res* (gemelo) — [PubMed](https://pubmed.ncbi.nlm.nih.gov/37015022/) · 14. Wakahara et al., 2013, *Med Sci Sports Exerc* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/23657165/)
15. Yang et al., 2018, *Front Physiol* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/29967584/) · 16. Marshall et al., 2021, *Eur J Appl Physiol* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/34350481/)
17. Cheung et al., 2003, *Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/12617692/) · 18. Damas et al., 2016, *J Physiol* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/27219125/)
19. Bell et al., 2023, *Sports Med Open* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/37730925/) · 20. Rogerson et al., 2024, *Sports Med Open* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/38499934/)
21. Coleman et al., 2024, *PeerJ* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/38274324/) · 22. Pancar et al., 2026, *Sci Rep* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/41730991/)
23. Fradkin et al., 2010, *J Strength Cond Res* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/19996770/) · 24. Abad et al., 2011, *J Strength Cond Res* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/21544000/)
25. Barroso et al., 2013, *J Strength Cond Res* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/22692116/) · 26. Viveiros et al., 2024, *J Bodyw Mov Ther* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/39593476/)
27. Ribeiro et al., 2020, *Int J Environ Res Public Health* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/32971729/) · 28. Soligard et al., 2008, *BMJ* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/19066253/)
29. Lauersen et al., 2014, *Br J Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/24100287/) · 30. Bonilla et al., 2022, *Int J Environ Res Public Health* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/36232010/)
31. Simão et al., 2012, *Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/22292516/) · 32. Fyfe et al., 2022, *Sports Med* — [PubMed](https://pubmed.ncbi.nlm.nih.gov/34822137/)
33. Kassiano et al., 2023, *J Strength Cond Res* (ROM de gemelo) — [PubMed](https://pubmed.ncbi.nlm.nih.gov/37015016/) · 34. Interno: [02 — Sobrecarga y autorregulación](02-ciencia-sobrecarga.md)
