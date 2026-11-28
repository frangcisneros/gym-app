# 02 — Sobrecarga progresiva y autorregulación: evidencia científica y reglas implementables

**Alcance.** Revisión de evidencia sobre proximidad al fallo/RIR, doble progresión, volumen, frecuencia, progresión de fuerza, rangos de reps, estimación de carga, descanso y autorregulación, traducida a reglas para GymApp. **Búsqueda:** PubMed/eutils y PMC, consultas del 2026-11-28, priorizando revisiones sistemáticas (RS), meta-análisis (MA) y ECAs. **No se modificó código de la app.**

**Etiquetas usadas:** [MA] meta-análisis o RS · [ECA] ensayo controlado aleatorizado · [OBS] observacional/mecanicista · [X] extrapolación razonada, no medida directamente · [SV] sin verificar / sin respaldo directo.

> **Revisión 2026-11-28 (post-review):** corregidas R2 (doble progresión en 3 estados, RIR contra `targetRir` y fallo de piso recién a las 2 sesiones), R3 (deload sistémico con 2+ criterios; el estancamiento local lo resuelve R2) y R4 (guarda de Epley para 1 rep al fallo). §2: se verificó que **no hay un MA que cuantifique sesgo direccional de RIR**; se citan Halperin & Emanuel 2020 y Holmes 2026.

---

## Resumen ejecutivo

1. **El fallo no es obligatorio**: llegar al fallo momentáneo no supera al no-fallo para hipertrofia (diferencia trivial, ES 0.19) ni para fuerza; la hipertrofia sí mejora cuanto más cerca del fallo se termina la serie ([Refalo et al., 2023](https://pubmed.ncbi.nlm.nih.gov/36334240/); [Robinson et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/)).
2. **Zona útil de esfuerzo: RIR 0–3**, con default 1–2. RIR ≥4 es dosis insuficiente (curva dosis-respuesta de proximidad al fallo); RIR 0 sistemático agrega fatiga sin beneficio proporcional ([Robinson et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/)).
3. **Principiantes**: pedir RIR es aceptable; la precisión no difiere entre novatos y experimentados en sentadilla al 70% 1RM, y la estimación es entrenable (error medio absoluto baja hasta ~2.3 reps en 6 sesiones) ([Droguett et al., 2025](https://pubmed.ncbi.nlm.nih.gov/42211811/); [Wiedenmann et al., 2026](https://pubmed.ncbi.nlm.nih.gov/42632893/)).
4. **Doble progresión** (reps primero, después carga) no tiene ECAs que la comparen contra progresión fija, pero es la aplicación directa de dos hechos sólidos: la relación carga-reps es un continuo de 5–30 reps y la sobrecarga explícita evita que el esfuerzo relativo caiga ([Schoenfeld et al., 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/); [Ferrari et al., 2026](https://pubmed.ncbi.nlm.nih.gov/42880344/)).
5. **Volumen**: dosis-respuesta positiva con retornos decrecientes para hipertrofia; la fuerza responde más rápido y se estanca antes ([Pelland et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/); [Schoenfeld et al., 2017](https://pubmed.ncbi.nlm.nih.gov/27433992/)). MEV/MAV/MRV **no** son constructos medidos: son un modelo propietario de coaching.
6. **Frecuencia**: entrenar cada músculo 2×/semana supera a 1× para hipertrofia cuando el volumen se reparte en dos sesiones (2016); con el volumen equiparado, un meta-análisis posterior no halla diferencia (2019), así que la frecuencia opera como distribución del volumen ([Schoenfeld et al., 2016](https://pubmed.ncbi.nlm.nih.gov/27102172/); [Schoenfeld et al., 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/)).
7. **Deload**: no hay ECAs que definan criterios; la regla propuesta usa 2 fallos consecutivos o 3 sesiones sin progreso como disparador [SV].
8. **Descanso**: 3 min > 1 min para fuerza e hipertrofia en entrenados; en principiantes 60–120 s alcanza para fuerza ([Schoenfeld et al., 2016](https://pubmed.ncbi.nlm.nih.gov/26605807/); [Grgic et al., 2018](https://pubmed.ncbi.nlm.nih.gov/28933024/)).
9. **Carga objetivo**: preferir "mismo peso +1 rep" antes que estimar 1RM; la estimación submaximal pierde validez al aumentar las reps ([Whisenant et al., 2003](https://pubmed.ncbi.nlm.nih.gov/12741856/)).
10. **Autorregulación**: RIR declarado, reps logradas vs objetivo, tendencia de e1RM y PRs alcanzan y sobran; no hay evidencia para cuestionarios largos de readiness ni para HRV como insumo de carga [SV].

---

## 1. Proximidad al fallo (RIR 0–3) e hipertrofia/fuerza

**Hallazgo principal.** RS+MA de 15 estudios: fallo vs no fallo (cualquier definición) da ventaja trivial en hipertrofia (ES 0.19; IC95% 0.00–0.37; p=0.045) y **ninguna** ventaja para fallo momentáneo (ES 0.12; IC95% −0.13–0.37). No hubo moderación por carga relativa ni por volumen ([Refalo et al., 2023](https://pubmed.ncbi.nlm.nih.gov/36334240/)).

**Matiz decisivo.** Meta-regresiones continuas: para **fuerza**, las pendientes del RIR estimado contienen el cero → la fuerza es similar en un rango amplio de RIR; para **hipertrofia**, las pendientes son negativas y excluyen el cero → más hipertrofia cuanto más cerca del fallo ([Robinson et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/)). Es exploratorio: los propios autores piden cautela por la calidad de la estimación de RIR.

**Fallo como variable categórica.** 15 estudios: sin diferencias en fuerza (ES −0.09; IC95% −0.22–0.05) ni hipertrofia (ES 0.22; IC95% −0.11–0.55); en entrenados el fallo favoreció hipertrofia (ES 0.15; IC95% 0.03–0.26), y en estudios con volumen no equiparado el no-fallo favoreció fuerza ([Grgic et al., 2022](https://pubmed.ncbi.nlm.nih.gov/33497853/)).

**Costo del fallo.** Cerca del fallo aumentan fatiga neuromuscular, daño muscular y disconfort percibido, sin retorno proporcional en hipertrofia ([Refalo et al., 2022, scoping review](https://pubmed.ncbi.nlm.nih.gov/35658845/)). Esto justifica reservarlo a series finales y ejercicios de bajo riesgo.

**RIR por tipo de ejercicio.** No existe moderación meta-analítica por tipo de ejercicio (compuesto vs aislado, libre vs máquina): Grgic et al. (2022) analizó selección de ejercicio solo para fuerza y no halló diferencias ([Grgic et al., 2022](https://pubmed.ncbi.nlm.nih.gov/33497853/)). La recomendación diferenciada es **extrapolación** [X] basada en costo de fatiga/seguridad, no en evidencia directa:

| Tipo de ejercicio | RIR objetivo (default) | Rango permitido | Razón |
|---|---|---|---|
| Compuesto con barra (sentadilla, PM, peso muerto) | 2 | 1–3 | Mayor costo sistémico y de seguridad; el fallo no aporta hipertrofia extra ([Refalo et al., 2023](https://pubmed.ncbi.nlm.nih.gov/36334240/)) |
| Compuesto en máquina / multipower | 1–2 | 0–3 | Riesgo controlado, permite acercarse algo más |
| Aislado en máquina o polea | 1 | 0–2 | Bajo riesgo; la hipertrofia se beneficia de mayor proximidad ([Robinson et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/)) |
| Aislado libre (mancuernas, curl, elevaciones) | 1 | 0–2 | Ídem, con cuidado si hay dolor articular |

**Implicancia para la app.** No preguntar "¿llegaste al fallo?" como variable principal: preguntar RIR 0–3 y tratar RIR 0 como fallo. El objetivo por defecto debe ser RIR 1–2, nunca RIR 0 obligatorio.

---

## 2. ¿Es válido pedirle RIR a un principiante?

**Hallazgo.** La escala RIR (RPE-10 = 0 RIR, RPE-9 = 1 RIR, …) fue validada en sentadilla comparando experimentados (5.2 ± 3.5 años) y novatos (0.4 ± 0.6 años): **sin diferencias** entre grupos en RPE/RIR a 60%, 75% y en una serie de 8 reps al 70% 1RM; fuerte relación inversa velocidad–RPE (r ≈ −0.77 a −0.88) ([Zourdos et al., 2016](https://pubmed.ncbi.nlm.nih.gov/26049792/)).

**Confirmación reciente.** En sentadilla Smith al 70% 1RM (RIR1 y RIR3), con velocidad media propulsiva como criterio objetivo, no hubo diferencias de precisión entre ≥18 meses y <18 meses de experiencia ([Droguett et al., 2025](https://pubmed.ncbi.nlm.nih.gov/42211811/)). En máquinas (press de pecho, extensión de rodilla), RIR y RPE de Borg tuvieron precisión equivalente y el nivel de entrenamiento no cambió la diferencia ([Holmes et al., 2026](https://pubmed.ncbi.nlm.nih.gov/43034269/)).

**Error típico y magnitud.** El error absoluto medio puede reducirse hasta ~2.3 reps entre la sesión 1 y la 6 de familiarización, sin diferencias por edad: la estimación de RIR es una **habilidad entrenable** ([Wiedenmann et al., 2026](https://pubmed.ncbi.nlm.nih.gov/42632893/)). Es decir, en las primeras sesiones el RIR declarado puede desviarse 1–3 reps [X]; el sesgo se corrige con práctica y anclajes. No se confirmó dirección sistemática del sesgo (sobre- vs subestimación) en principiantes [SV]. **Verificación 2026-11-28:** se buscó el meta-análisis que suele citarse sobre subestimación de reps en reserva y no se localizó; el trabajo de Halperin es una revisión metodológica de validez del RPE ([Halperin & Emanuel, 2020](https://pubmed.ncbi.nlm.nih.gov/31745731/)), no un MA de sesgo direccional. Holmes 2026 no halla diferencia de precisión entre RIR y RPE y Wiedenmann 2026 mide entrenabilidad. La dirección del error individual sigue sin cuantificarse [SV], así que la app no puede asumir "el usuario frena antes": debe calibrar con reps logradas y algún AMRAP ocasional.

**Mitigación recomendada.**
- **Fallo sí/no + RIR opcional**: preguntar solo "¿cuántas reps más podrías hacer?" con chips 0 / 1 / 2 / 3 / 4+ / **no sé**. Si elige "no sé", no bloquear: la app progresa con la regla de reps y usa RIR solo cuando existe.
- **Anclaje previo**: micro-tutorial de 1 pantalla con la definición operativa ("RIR 2 = podrías hacer 2 reps más con la misma técnica") y un ejemplo.
- **Calibración periódica**: en un ejercicio aislado de bajo riesgo, 1 serie AMRAP técnico cada 4–6 semanas para calibrar el RIR del usuario contra reps reales; comparar y mostrar su error histórico.
- **Nunca prescribir RIR 0 en básicos con barra a un principiante**: es práctica de seguridad, no evidencia [X].

---

## 3. Doble progresión: evidencia y esquema reps-first → peso

**Evidencia directa: inexistente.** No hay ECAs que comparen doble progresión contra progresión fija de carga en PubMed (búsqueda 2026-11-28: sin resultados pertinentes) [SV]. Lo que sí está respaldado son sus dos premisas:

- La hipertrofia se obtiene en un espectro amplio de cargas (~30–85% 1RM; ~5–30 reps) cuando el esfuerzo es alto; el "continuo de repeticiones" clásico no se sostiene ([Schoenfeld et al., 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/)). → Subir reps dentro de un rango antes de subir peso es fisiológicamente válido.
- Sin sobrecarga explícita, el esfuerzo relativo **cae**: en un ECA de 24 sesiones, el grupo sin sobrecarga pasó de RIR 1.50 a RIR 4.08, mientras el grupo con sobrecarga se mantuvo en RIR 0.20–0.47; la hipertrofia fue similar hasta la sesión 18 pero mayor en las últimas 6 sesiones con sobrecarga ([Ferrari et al., 2026](https://pubmed.ncbi.nlm.nih.gov/42880344/)). → Hace falta un disparador explícito de progresión.
- El criterio clásico de progresión es exactamente el de doble progresión: **aumentar 2–10% la carga cuando se pueden hacer 1–2 reps por encima del objetivo** ([ACSM, 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/)).

**Esquema recomendado (reps-first → peso).**
1. Prescribir un rango, no un número: p. ej. 8–12 (compuesto hipertrofia), 10–15 (aislado/máquina), 4–6 (fuerza).
2. Empezar en el **piso del rango** (p. ej. 8) con RIR objetivo 2.
3. Cada sesión exitosa: **+1 rep** sobre el objetivo, manteniendo peso y RIR objetivo.
4. Cuando se alcanza el **techo del rango con todas las series** y RIR ≤ objetivo+1: **subir carga** un incremento mínimo y volver al piso del rango (p. ej. 3×12 a RIR 2 → +2.5 kg y apuntar a 8).
5. Si el incremento mínimo supera 10% de la carga: hacer una sesión puente sumando 1–2 reps extra (rango extendido) antes de subir.

**Incrementos mínimos razonables** (dependen del equipamiento real del gimnasio; [SV] el salto exacto):

| Equipamiento | Incremento típico | Regla de uso |
|---|---|---|
| Barra olímpica | 2.5 kg (2 × 1.25 kg) | Default; microplacas 0.5–1 kg si 2.5 kg > 5% de la carga |
| Mancuernas fijas | 2–2.5 kg por mano (salto total 4–5 kg) | Si el salto > 10%, progresar reps antes de cambiar de mancuerna |
| Mancuernas ajustables | 2.5 kg por mancuerna (1.25 kg/lado) | Default para casa |
| Máquina de placas / stack | 2.5–5 kg según pila | Preferir el escalón menor; si es 5 kg y > 10%, puente de reps |
| Polea / cable | 2.5 kg (algunas 1.25 kg) | Default 2.5 kg |
| Peso corporal / bandas | reps, tempo, rango, asistencia | Nunca "carga" hasta dominar progresión por reps |

**Regla de oro:** el incremento elegido debe caer, cuando sea posible, en la ventana **2–10% de la carga actual** ([ACSM, 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/)). Fuera de esa ventana, ajustar por reps.

---

## 4. Volumen: dosis-respuesta series/semana

**Lo respaldado.** MA de 15 estudios (34 grupos): relación graduada volumen→hipertrofia; cada serie semanal adicional suma ES 0.023 (≈ +0.37% de ganancia); volumen alto vs bajo difiere ES 0.241 (≈ +3.9%) ([Schoenfeld et al., 2017](https://pubmed.ncbi.nlm.nih.gov/27433992/)). ECA en entrenados: 1 vs 3 vs 5 series por ejercicio, 3 sesiones/semana, 8 semanas → fuerza y resistencia similares, pero mayor hipertrofia con más series (flexores de codo, muslo medio y lateral) ([Schoenfeld et al., 2019](https://pubmed.ncbi.nlm.nih.gov/30153194/)).

**Actualización 2024/2026.** Meta-regresiones con 67 estudios y 2058 participantes: probabilidad posterior del 100% de pendiente > 0 para volumen sobre hipertrofia **y** fuerza, con **retornos decrecientes** (más pronunciados en fuerza); distinguir series directas vs indirectas (método "fraccional": directa=1, fraccional=0.5, indirecta=0) resultó esencial ([Pelland et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)). Este trabajo circuló como preprint en 2024 ("Pelland 2024") y se publicó en *Sports Medicine* 2026;56(2):481–505.

**MEV/MAV/MRV: qué es ciencia y qué no.** Lo respaldado es solo la forma de la curva (monótona, cóncava, sin umbral identificado). **MEV, MAV y MRV son etiquetas de un modelo propietario de coaching (RP/Israetel)**, no variables medidas en estudios: no hay validación experimental de sus valores ni de sus puntos de corte [SV]. Tampoco está establecido un techo: los estudios rara vez superan ~20–25 series directas/semana, así que el beneficio por encima de ~20 es incierto [SV].

**Implementable sin inventar ciencia.**
- Contar **series directas + 0.5 × indirectas** por músculo/semana ([Pelland et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)).
- Arranque: 8–12 series directas/músculo/semana (novato) y 12–16 (intermedio); sumar +1–2 series/semana si el rendimiento se mantiene y el RIR está en objetivo.
- Aviso suave por encima de 20; no bloquear.
- Alerta de volumen bajo por debajo de 6.

---

## 5. Frecuencia 2 vs 1 con volumen equiparado

**Hallazgo.** MA de 10 estudios: 2×/semana por grupo muscular produce mayor hipertrofia que 1×/semana cuando el volumen está equiparado (ES 0.49 vs 0.30; p=0.002) ([Schoenfeld et al., 2016](https://pubmed.ncbi.nlm.nih.gov/27102172/)). MA posterior de 25 estudios: **sin diferencias** entre frecuencias con volumen equiparado; la ventaja de mayor frecuencia aparece solo en análisis de estudios sin volumen equiparado y es modesta ([Schoenfeld et al., 2019](https://pubmed.ncbi.nlm.nih.gov/30558493/)).

**Lectura integrada.** La frecuencia es principalmente una **herramienta de distribución del volumen** y de calidad de serie, no una variable mágica. Meta-regresión 2026: efecto de frecuencia sobre hipertrofia compatible con nulo (probabilidad posterior < 100%), sobre fuerza positivo con retornos decrecientes ([Pelland et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/)).

**Regla:** cada músculo ≥ 2 sesiones/semana cuando el volumen semanal sea ≥ 10 series; con volúmenes muy bajos (< 6 series/semana), 1 sesión puede ser suficiente [X].

---

## 6. Progresión de fuerza esperada y criterios de deload

**Progresión esperada.** No hay MA que fije un %/semana normativo; los datos de progresión son heterogéneos y dependen de edad, técnica, sueño y nutrición [SV]. Lo que sí es citable es la guía de progresión del ACSM: aumentos de **2–10% de carga** cuando se excede el objetivo en 1–2 reps, con 8–12 RM para novatos y rangos más amplios (1–12 RM) para intermedios/avanzados ([ACSM, 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/)). En la práctica [X]:

| Nivel | Ritmo esperable de carga (básicos) | Equivalente aproximado |
|---|---|---|
| Novato (0–6 meses) | 1–2% / semana o un salto de 2.5–5 kg cada 1–2 semanas | 8–12% en 8 semanas [SV] |
| Intermedio (6–24 meses) | 0.5–1% / semana | 2.5–5 kg por mes por ejercicio [SV] |
| Avanzado | < 0.5% / semana; progreso por mesociclo | meses por salto [SV] |

**Señales de estancamiento (operacionalizables).**
- 2 sesiones consecutivas sin alcanzar el piso del rango con la misma carga.
- 3 sesiones consecutivas sin ningún PR (peso o reps) en el ejercicio.
- RIR declarado ≤ 1 en la mayoría de las series **y** reps en descenso (fatiga acumulada, no falta de estímulo).
- Dolor articular persistente reportado.
- Tendencia de e1RM plana ≥ 3 semanas.

**Deload: qué dice la evidencia.** No existen ECAs que comparen protocolos de deload ni que definan umbrales; la práctica se apoya en el modelo de fatiga y en que las pérdidas por 1–2 semanas de reducción son mínimas [SV]. Recomendación conservadora (marcada como práctica, no evidencia):
- 1 semana, **volumen −40/−50%** (misma carga o −5/−10%), RIR objetivo ≥ 3.
- Disparar con cualquiera de las señales **sostenidas** (2 sesiones falladas, 3 sin PR, tendencia bajando con RIR ≤1, dolor persistente), nunca con una sesión mala aislada.
- No usar deload por calendario fijo: no hay evidencia de que sea superior a hacerlo por rendimiento [SV].

---

## 7. Rango de reps e hipertrofia (5–30)

**Hallazgo.** La evidencia no sostiene el "continuo de repeticiones": la hipertrofia se logra en un espectro amplio de cargas (aprox. 30–85% 1RM, ~5–30 reps) cuando el esfuerzo es alto; cargas bajas al fallo pueden igualar a cargas altas en hipertrofia, mientras las cargas altas siguen siendo superiores para fuerza máxima ([Schoenfeld et al., 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/)). Análisis por fibra (preliminar, 8 estudios): posible patrón de crecimiento específico por carga, con IC que cruzan cero → no concluyente ([Varovic et al., 2026](https://pubmed.ncbi.nlm.nih.gov/42903128/)).

**Implicancia para "subí reps antes que peso".** Es válido: dentro de ~5–30 reps, más reps con la misma carga siguen siendo estímulo suficiente siempre que el RIR se mantenga bajo. Para **fuerza** conviene no alejarse de cargas altas: mantener los básicos en 4–8 reps y usar rangos altos en aislados/máquinas ([Schoenfeld et al., 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/)).

**Rangos sugeridos por objetivo (defaults):**

| Objetivo | Rango | RIR default |
|---|---|---|
| Fuerza | 4–6 | 2 |
| Hipertrofia compuesto | 7–10 | 2 |
| Hipertrofia aislado/máquina | 10–15 | 1 |
| Aislamiento de alto reps / bombeo | 12–20 | 1 |

---

## 8. Cómo calcular la carga objetivo de la próxima sesión

**Regla base: repetir peso +1 rep.** Es más robusta que estimar 1RM porque no propaga el error de la estimación. Las ecuaciones de predicción submaximal pierden validez a medida que aumentan las reps realizadas, y la validez depende del número de reps completadas (mayor con menos reps) ([Whisenant et al., 2003](https://pubmed.ncbi.nlm.nih.gov/12741856/)).

**1RM estimado (Epley).** e1RM = peso × (1 + (reps + RIR) / 30). Despejada para prescribir: carga = e1RM / (1 + (reps objetivo + RIR objetivo) / 30). Usar solo series con ≤ 10 reps y RIR ≤ 3, y mediana móvil de las 3 mejores estimaciones; banda de error realista ±5–10% [X].

**Validez del RIR para estimar carga.** En powerlifters, la correlación entre %1RM y RPE fue muy fuerte en sentadilla, press banca y peso muerto (r = 0.88–0.91), lo que respalda usar RPE/RIR para prescribir intensidad ([Helms et al., 2017](https://pubmed.ncbi.nlm.nih.gov/27243918/)). En la escala original, RIR 1–3 fue el rango de uso práctico ([Zourdos et al., 2016](https://pubmed.ncbi.nlm.nih.gov/26049792/)).

### Tabla resumen %1RM ↔ reps al fallo ↔ RIR (derivada de Epley)

Filas calculadas como reps al fallo ≈ 30 × (100/%1RM − 1); las columnas RIR indican las reps a realizar para ese objetivo. **Aproximada y poblacional**: el %1RM real para un mismo número de reps varía entre personas y ejercicios ([Whisenant et al., 2003](https://pubmed.ncbi.nlm.nih.gov/12741856/)) [SV en la tabla].

| %1RM | Reps al fallo (est.) | RIR 0 | RIR 1 | RIR 2 | RIR 3 |
|---|---|---|---|---|---|
| 95% | ~2 | 2 | 1 | — | — |
| 90% | ~3 | 3 | 2 | 1 | — |
| 87.5% | ~4 | 4 | 3 | 2 | 1 |
| 85% | ~5 | 5 | 4 | 3 | 2 |
| 82.5% | ~6 | 6 | 5 | 4 | 3 |
| 80% | ~7–8 | 7–8 | 6–7 | 5–6 | 4–5 |
| 77.5% | ~9 | 9 | 8 | 7 | 6 |
| 75% | ~10 | 10 | 9 | 8 | 7 |
| 72.5% | ~11 | 11 | 10 | 9 | 8 |
| 70% | ~13 | 13 | 12 | 11 | 10 |
| 67.5% | ~14 | 14 | 13 | 12 | 11 |
| 65% | ~16 | 16 | 15 | 14 | 13 |
| 60% | ~20 | 20 | 19 | 18 | 17 |

**Uso en la app.** Mostrar la carga objetivo como recomendación con banda (±2.5 kg o ±5%) y priorizar el historial del usuario sobre la tabla: si hizo 3×10 con 40 kg a RIR 2, la próxima es 40 kg + 1 rep, no un % teórico.

---

## 9. Descanso entre series

**Hipertrofia y fuerza.** ECA en entrenados (8 semanas, 1 min vs 3 min, mismo programa): 3 min produjo mayor 1RM en sentadilla y press banca y mayor grosor del muslo anterior (tríceps con tendencia p=0.06) ([Schoenfeld et al., 2016](https://pubmed.ncbi.nlm.nih.gov/26605807/)). RS de hipertrofia: descansos cortos y largos pueden servir, con posible ventaja del largo en entrenados ([Grgic et al., 2017](https://pubmed.ncbi.nlm.nih.gov/28641044/)).

**Fuerza por nivel.** RS de 23 estudios: descansos cortos (< 60 s) igual producen ganancias de fuerza, pero los largos (> 2 min) son necesarios para maximizarla en entrenados; en no entrenados 60–120 s son suficientes ([Grgic et al., 2018](https://pubmed.ncbi.nlm.nih.gov/28933024/)).

**Matiz importante.** ECA con carga alta: los intervalos largos mostraron mayor cambio absoluto de sección muscular, pero la conclusión de los autores es que el **volumen acumulado (volume load)** primó para hipertrofia y el mantenimiento de cargas altas para fuerza, independientemente del intervalo ([Longo et al., 2022](https://pubmed.ncbi.nlm.nih.gov/35622106/)).

**Defaults para el timer.**
- Compuesto con barra: 150–180 s.
- Compuesto en máquina: 120 s.
- Aislado/máquina: 60–90 s.
- Si la serie fue a RIR 0–1 en un compuesto: +30 s sobre el default.
- En fases de fuerza: 180 s mínimo.

---

## 10. Autorregulación sin encuestas largas

**Señales con respaldo (y costo de UI bajo).**
1. **Reps logradas vs objetivo** — la señal más confiable y ubicua: no depende de percepción y ya está en el historial.
2. **RIR declarado** (opcional, 1 toque): válido para prescribir intensidad y entrenable ([Zourdos et al., 2016](https://pubmed.ncbi.nlm.nih.gov/26049792/); [Helms et al., 2017](https://pubmed.ncbi.nlm.nih.gov/27243918/); [Wiedenmann et al., 2026](https://pubmed.ncbi.nlm.nih.gov/42632893/)).
3. **PRs y tendencia de e1RM** — mejor indicador de progreso real que el peso levantado absoluto.
4. **RIR vs reps reales**: si declara RIR 2 y en las series siguientes las reps caen en picada, el RIR estaba sobreestimado; corregir con la calibración AMRAP.
5. **Fatiga/dolor**: un solo toque ("todo bien / cansado / dolor") y solo para disparar deload, no para ajustar cada serie.

**Lo que la evidencia respalda como autorregulación global.** La autoregulación por rendimiento (APRE) superó a la periodización lineal en 6 semanas para 1RM de press banca y sentadilla en atletas universitarios ([Mann et al., 2010](https://pubmed.ncbi.nlm.nih.gov/20543732/)). El RPE/RIR tiene validez de constructo frente a velocidad e intensidad ([Petro et al., 2025](https://pubmed.ncbi.nlm.nih.gov/38910451/)).

**Lo que no se debe implementar por falta de evidencia** (ver sección final): cuestionarios largos de readiness, HRV, ajustes por "fatiga percibida" sin anclaje a reps/RIR [SV]. El costo de UI no se justifica: ninguna de esas señales demostró mejorar adaptaciones frente a reps+RIR.

---

## Reglas implementables

### R1. Prescripción inicial de carga (primera sesión de un ejercicio)

```
fun prescribir(ejercicio, e1RM, objetivo, nivel):
    rango = if (objetivo == FUERZA) [4, 6]
            else if (esAislado(ejercicio)) [10, 15]
            else [7, 10]
    rirObj = if (esCompuestoLibre(ejercicio)) 2 else 1
    if (nivel == PRINCIPIANTE && esCompuestoLibre(ejercicio)) rirObj = 2
    repsObj = rango.min                      // arrancar en el piso del rango (coherente con §3)
    carga = e1RM / (1 + (repsObj + rirObj) / 30)
    carga = redondearAIncremento(carga, equipamiento(ejercicio), haciaAbajo = true)
    return Prescripcion(carga, repsObj, rirObj, rango)
```

### R2. Doble progresión al cerrar el ejercicio (núcleo del sistema)

```
fun alCerrarEjercicio(sesion, ejercicio):
    p = prescripcionVigente(ejercicio)
    series = sesion.seriesDe(ejercicio)         // solo series de trabajo (sin calentamiento)
    reps = series.map(s -> s.reps)
    rirs = series.map(s -> s.rir)                // null si el usuario no respondió

    // Señal de esfuerzo: progresar sólo si el RIR declarado no supera el objetivo + 1.
    // Sin RIR declarado manda la reps lograda. Declarar "muy lejos del fallo" NO habilita subir peso.
    // Sólo restringen las series con RIR declarado (null = "no sé", se ignora).
    rirOk = rirs.filter { it != null }.all { it <= p.targetRir + 1 }

    // Tres estados (esto es doble progresión, no progresión lineal):
    //   1) todas las series en el tope del rango -> subir peso y volver al piso
    //   2) todas las series >= reps objetivo      -> +1 rep con el mismo peso
    //   3) no cumplió el objetivo                 -> mantener
    cumplioTope   = reps.all { it >= p.rango.max } && rirOk
    cumplioObj    = reps.all { it >= p.repsObj } && rirOk
    falloPiso     = reps.last() < p.rango.min
    falloPisoPrev = sesionAnterior(ejercicio)?.falloPiso == true
    inc           = incrementoMinimo(equipamiento(ejercicio))
    saltoGrande   = inc > 0.10 * p.carga         // incremento > 10% de la carga

    if (falloPiso && falloPisoPrev):
        // Estancamiento LOCAL del ejercicio: 2 sesiones seguidas bajo el piso -> -5% sólo acá
        proxima = p.con(carga = redondear(p.carga * 0.95), repsObj = p.repsObj)
    else if (cumplioTope):
        if (saltoGrande):
            proxima = p.con(repsObj = min(p.repsObj + 1, p.rango.max + 2))  // puente: rango extendido
        else:
            proxima = p.con(carga = p.carga + inc,
                            repsObj = p.rango.min)            // +2.5 kg y volver al piso del rango
            registrarProgresion(ejercicio)
    else if (cumplioObj):
        proxima = p.con(repsObj = min(p.repsObj + 1, p.rango.max))   // reps primero, mismo peso
    else:
        proxima = p                                                   // no progresó: mantener

    // Señal explícita del chip "4+" (no un default): si TODAS las series se declararon 4+ y se
    // cumplió el objetivo, el peso quedó liviano -> subir un escalón.
    if (proxima == p && reps.all { it >= p.repsObj } && rirs.isNotEmpty() && rirs.all { it != null && it >= 4 }):
        proxima = p.con(carga = p.carga + inc, repsObj = p.rango.min)
    return proxima
```

### R3. Detección de deload

```
fun sugerirDeloadSistemico(historial, ejercicio):
    fallos   = sesionesConsecutivasConMismaCargaBajoObjetivo(ejercicio)   // reps < rango.min
    sinPR    = sesionesDesdeUltimaProgresion(ejercicio)
    bajando  = tendenciaReps(ultimas 2 sesiones) == DESCENDENTE
    rirBajo  = rirPromedio(ultimas 2 sesiones) != null && rirPromedio <= 1
    dolor    = dolorArticular(14d)

    criterios = [fallos >= 2, sinPR >= 3, (bajando && rirBajo), dolor].count { it }

    // Un solo criterio no justifica descarga: "3 sesiones sin PR" en un accesorio es normal.
    if (criterios >= 2):
        return Deload(dias = 7,
                      seriesFactor = 0.5,       // -50% de series
                      cargaFactor  = 1.0,       // misma carga: bajar intensidad no aporta
                      rirObj       = 3)
    // El estancamiento local de UN ejercicio no es deload: lo resuelve R2 (-5% tras 2 sesiones).
    return null
```

### R4. Estimación de e1RM y carga objetivo

```
fun e1RM(peso, reps, rir) =
    if (reps + rir <= 1) peso                                  // guarda: 1 rep al fallo = el peso
    else peso * (1 + (reps + rir) / 30)                        // Epley extendido

fun cargaObjetivo(repsObj, rirObj, e1rm) = e1rm / (1 + (repsObj + rirObj) / 30)

fun e1RMConfiable(serie) =
    serie.reps <= 10 && serie.rir != null && serie.rir <= 3     // fuera de esto, no usar

fun e1RMDeUsuario(historial):                                  // mediana de las 3 mejores
    validas = historial.filter(e1RMConfiable).map(calcular).sortedDesc().take(3)
    return if (validas.isEmpty()) null else mediana(validas)
```

### R5. Guardarraíl de volumen semanal (por músculo)

```
fun volumenSemanal(musculo):
    directas     = sumaSeries(musculo, tipo = DIRECTA)       // peso 1.0
    fraccionales = sumaSeries(musculo, tipo = FRACCIONAL)    // peso 0.5 (ej.: press banca -> tríceps)
    indirectas   = sumaSeries(musculo, tipo = INDIRECTA)     // peso 0 (no suman)
    return directas + 0.5 * fraccionales

fun alertaVolumen(total):
    if (total < 6)  return "bajo"                  // sugerir 2ª sesión o +series
    if (total <= 20) return "ok"
    return "aviso: sin evidencia de beneficio extra"       // [SV]
```

> Nota de implementación: el conteo "fraccional" (directa = 1, fraccional = 0.5, indirecta = 0) es el que mejor predijo adaptaciones en [Pelland et al., 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/). Clasificar cada ejercicio por músculo-objetivo es un dato de catálogo, no una estimación en runtime.

### R6. Pregunta de RIR post-serie (UI mínima)

```
fun preguntarRIR(serie):
    opciones = ["0 (fallo)", "1", "2", "3", "4+", "no sé"]
    r = mostrarChips(opciones)          // 1 toque, sin teclado, saltable
    if (r == "no sé" || r == null) return null
    return parsearRIR(r)                // "0 (fallo)" -> 0, "4+" -> 4
```

---

## Defaults recomendados

| Parámetro | Default | Base |
|---|---|---|
| RIR objetivo compuesto libre | 2 (rango 1–3) | [Refalo 2023](https://pubmed.ncbi.nlm.nih.gov/36334240/) / [Robinson 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/) |
| RIR objetivo aislado/máquina | 1 (rango 0–2) | [Robinson 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/) |
| RIR objetivo principiante | 2–3, siempre opcional | [Droguett 2025](https://pubmed.ncbi.nlm.nih.gov/42211811/) / [Zourdos 2016](https://pubmed.ncbi.nlm.nih.gov/26049792/) |
| Rango reps fuerza | 4–6 | [ACSM 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/) / [Schoenfeld 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/) |
| Rango reps hipertrofia (compuesto / aislado) | 7–10 / 10–15 | [Schoenfeld 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/) |
| Incremento barra | 2.5 kg | práctica + ventana 2–10% [ACSM 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/) |
| Incremento mancuernas | 2–2.5 kg/mano | ídem [SV por gimnasio] |
| Incremento máquina/polea | 2.5–5 kg | ídem [SV por gimnasio] |
| Descanso compuesto / aislado | 150–180 s / 60–90 s | [Schoenfeld 2016](https://pubmed.ncbi.nlm.nih.gov/26605807/) / [Grgic 2018](https://pubmed.ncbi.nlm.nih.gov/28933024/) |
| Volumen semanal por músculo | 10–16 (avisar >20) | [Schoenfeld 2017](https://pubmed.ncbi.nlm.nih.gov/27433992/) / [Pelland 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/) |
| Frecuencia mínima por músculo | 2×/semana si volumen ≥10 | [Schoenfeld 2016](https://pubmed.ncbi.nlm.nih.gov/27102172/) |
| Deload | 7 días, −50% series, −5% carga, RIR ≥3 | práctica [SV] |
| Banda de error de e1RM | ±5–10% | [Whisenant 2003](https://pubmed.ncbi.nlm.nih.gov/12741856/) [X] |

---

## Qué NO implementar (por falta de evidencia)

- **Fallo obligatorio** en todas las series o en la última serie de todo ejercicio: no superior a no-fallo para hipertrofia/fuerza ([Refalo 2023](https://pubmed.ncbi.nlm.nih.gov/36334240/); [Grgic 2022](https://pubmed.ncbi.nlm.nih.gov/33497853/)).
- **Etiquetas MEV/MAV/MRV** como si fueran medidas: no existen valores validados; usarlas solo como lenguaje de coaching, nunca como regla del motor [SV].
- **Prescripción por %1RM fijo** sin calibración individual: variabilidad alta entre personas y ejercicios ([Whisenant 2003](https://pubmed.ncbi.nlm.nih.gov/12741856/)).
- **RIR con decimales** (RIR 2.5): el error humano es de 1–3 reps; pedir precisión falsa empeora el dato [X].
- **Entrenamiento basado en velocidad (VBT)** en la app: requiere hardware, y los modelos de autorregulación por velocidad todavía se discuten ([Petro 2025](https://pubmed.ncbi.nlm.nih.gov/38910451/); [crítica de modelos de velocidad, 2025](https://pubmed.ncbi.nlm.nih.gov/39977021/)) [SV para móvil sin sensor].
- **Deload automático por una sola sesión mala** o por calendario fijo: sin respaldo [SV].
- **Cuestionarios de readiness, HRV o sueño** como insumo de ajuste de carga: sin evidencia de que mejoren adaptaciones frente a reps/RIR [SV].
- **Periodización por bloques automática** o cambios de rutina cada X semanas: no hay evidencia de superioridad frente a progresión simple con volumen y esfuerzo controlados [SV].

---

## Incertidumbre y límites

- **RIR es una estimación subjetiva**: los MA que la usan como variable continua asumen error de medición; los propios autores de [Robinson et al., 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/) califican su análisis como exploratorio. El motor debe tratar el RIR como señal ruidosa (suavizar, no reaccionar a una sola serie).
- **No hay evidencia directa de doble progresión** ni de esquemas concretos de incremento; la regla reps-first es una aplicación razonada de evidencia sobre carga, esfuerzo y sobrecarga ([Schoenfeld 2021](https://pubmed.ncbi.nlm.nih.gov/33671664/); [Ferrari 2026](https://pubmed.ncbi.nlm.nih.gov/42880344/)) [X].
- **No hay datos por tipo de ejercicio** (compuesto vs aislado) que fijen RIR distintos: la diferenciación es inferencia por costo de fatiga [X].
- **Umbrales de volumen >20 series** y **criterios de deload** no están validados en ECAs [SV].
- **Poblaciones**: los MA incluyen mayormente adultos jóvenes entrenados; generalización a principiantes, adultos mayores y personas con lesiones es limitada ([Refalo 2023](https://pubmed.ncbi.nlm.nih.gov/36334240/) lo señala explícitamente).
- **Fecha de corte**: 2026-11-28. Los meta-análisis 2026 usados (Pelland, Ferrari, Wiedenmann, Holmes, Varovic) son recientes y pueden tener réplicas o correcciones posteriores.
- La tabla %1RM↔RIR es **derivada de Epley** y poblacional; no reemplaza la calibración individual.

---

## Referencias

1. Refalo MC, Helms ER, Trexler ET, Hamilton DL, Fyfe JJ. Influence of Resistance Training Proximity-to-Failure on Skeletal Muscle Hypertrophy: A Systematic Review with Meta-analysis. *Sports Med.* 2023;53(3):649–665. [PubMed](https://pubmed.ncbi.nlm.nih.gov/36334240/) · [DOI](https://doi.org/10.1007/s40279-022-01784-y) · [PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC9935748/)
2. Refalo MC, Helms ER, Hamilton DL, Fyfe JJ. Towards an improved understanding of proximity-to-failure in resistance training…: a scoping review. *J Sports Sci.* 2022. [PubMed](https://pubmed.ncbi.nlm.nih.gov/35658845/)
3. Robinson ZP, Pelland JC, Remmert JF, Refalo MC, Jukic I, Steele J, Zourdos MC. Exploring the Dose-Response Relationship Between Estimated Resistance Training Proximity to Failure, Strength Gain, and Muscle Hypertrophy: A Series of Meta-Regressions. *Sports Med.* 2024;54(9):2209–2231. [PubMed](https://pubmed.ncbi.nlm.nih.gov/38970765/)
4. Grgic J, Schoenfeld BJ, Orazem J, Sabol F. Effects of resistance training performed to repetition failure or non-failure on muscular strength and hypertrophy: A systematic review and meta-analysis. *J Sport Health Sci.* 2022;11(2):202–211. [PubMed](https://pubmed.ncbi.nlm.nih.gov/33497853/)
5. Zourdos MC, Klemp A, Dolan C, et al. Novel Resistance Training-Specific Rating of Perceived Exertion Scale Measuring Repetitions in Reserve. *J Strength Cond Res.* 2016;30(1):267–275. [PubMed](https://pubmed.ncbi.nlm.nih.gov/26049792/)
6. Droguett FAB, Festa RR, et al. Objective Accuracy in Estimating Repetitions in Reserve in the Back Squat: An Analysis between Experienced vs. Novice Subjects. *J Hum Kinet.* 2025;102:145–158. [PubMed](https://pubmed.ncbi.nlm.nih.gov/42211811/)
7. Wiedenmann T, Kunellis D, et al. Trainability of repetitions-in-reserve estimation in younger and older adults. *BMC Sports Sci Med Rehabil.* 2026;18(1):375. [PubMed](https://pubmed.ncbi.nlm.nih.gov/42632893/)
8. Holmes G, Jones MD, et al. Accuracy of different methods for predicting proximity to failure during resistance training. *J Sports Sci.* 2026;44(24):3483–3493. [PubMed](https://pubmed.ncbi.nlm.nih.gov/43034269/)
9. Helms ER, Storey A, Cross MR, et al. RPE and Velocity Relationships for the Back Squat, Bench Press, and Deadlift in Powerlifters. *J Strength Cond Res.* 2017;31(2):292–297. [PubMed](https://pubmed.ncbi.nlm.nih.gov/27243918/)
10. Schoenfeld BJ, Ogborn D, Krieger JW. Dose-response relationship between weekly resistance training volume and increases in muscle mass. *J Sports Sci.* 2017;35(11):1073–1082. [PubMed](https://pubmed.ncbi.nlm.nih.gov/27433992/)
11. Pelland JC, Remmert JF, Robinson ZP, Hinson SR, Zourdos MC. The Resistance Training Dose Response: Meta-Regressions Exploring the Effects of Weekly Volume and Frequency on Muscle Hypertrophy and Strength Gains. *Sports Med.* 2026;56(2):481–505 (epub 2025-12-04; preprint 2024). [PubMed](https://pubmed.ncbi.nlm.nih.gov/41343037/)
12. Schoenfeld BJ, Contreras B, Krieger J, et al. Resistance Training Volume Enhances Muscle Hypertrophy but Not Strength in Trained Men. *Med Sci Sports Exerc.* 2019;51(1):94–103. [PubMed](https://pubmed.ncbi.nlm.nih.gov/30153194/)
13. Schoenfeld BJ, Ogborn D, Krieger JW. Effects of Resistance Training Frequency on Measures of Muscle Hypertrophy: A Systematic Review and Meta-Analysis. *Sports Med.* 2016;46(11):1689–1697. [PubMed](https://pubmed.ncbi.nlm.nih.gov/27102172/)
14. Schoenfeld BJ, Grgic J, Krieger J. How many times per week should a muscle be trained to maximize muscle hypertrophy? *J Sports Sci.* 2019;37(11):1286–1295. [PubMed](https://pubmed.ncbi.nlm.nih.gov/30558493/)
15. Schoenfeld BJ, Grgic J, Van Every DW, Plotkin DL. Loading Recommendations for Muscle Strength, Hypertrophy, and Local Endurance: A Re-Examination of the Repetition Continuum. *Sports (Basel).* 2021;9(2):32. [PubMed](https://pubmed.ncbi.nlm.nih.gov/33671664/)
16. Schoenfeld BJ, Pope ZK, et al. Longer Interset Rest Periods Enhance Muscle Strength and Hypertrophy in Resistance-Trained Men. *J Strength Cond Res.* 2016;30(7):1805–1812. [PubMed](https://pubmed.ncbi.nlm.nih.gov/26605807/)
17. Grgic J, Lazinica B, Schoenfeld BJ, Pedisic Z. The effects of short versus long inter-set rest intervals in resistance training on measures of muscle hypertrophy: A systematic review. *Eur J Sport Sci.* 2017;17(8):983–993. [PubMed](https://pubmed.ncbi.nlm.nih.gov/28641044/)
18. Grgic J, Schoenfeld BJ, Skrepnik M, Davies TB, Mikulic P. Effects of Rest Interval Duration in Resistance Training on Measures of Muscular Strength: A Systematic Review. *Sports Med.* 2018;48(1):137–151. [PubMed](https://pubmed.ncbi.nlm.nih.gov/28933024/)
19. Longo AR, Silva-Batista C, et al. Volume Load Rather Than Resting Interval Influences Muscle Hypertrophy During High-Intensity Resistance Training. *J Strength Cond Res.* 2022;36(6):1554–1559. [PubMed](https://pubmed.ncbi.nlm.nih.gov/35622106/)
20. American College of Sports Medicine. Progression models in resistance training for healthy adults. *Med Sci Sports Exerc.* 2009;41(3):687–708. [PubMed](https://pubmed.ncbi.nlm.nih.gov/19204579/)
21. Mann JB, Thyfault JP, Ivey PA, Sayers SP. The effect of autoregulatory progressive resistance exercise vs. linear periodization on strength improvement in college athletes. *J Strength Cond Res.* 2010;24(7):1718–1723. [PubMed](https://pubmed.ncbi.nlm.nih.gov/20543732/)
22. Ferrari O, Silva DG, et al. Time course of muscle hypertrophy with and without progressive overload. *Int J Sports Med.* 2026 (online ahead of print). [PubMed](https://pubmed.ncbi.nlm.nih.gov/42880344/)
23. Petro JL, Ferrari G, et al. Validity of Rating of Perceived Exertion Scales in Relation to Movement Velocity and Exercise Intensity During Resistance-Exercise: A Systematic Review. *Sports Health.* 2025. [PubMed](https://pubmed.ncbi.nlm.nih.gov/38910451/)
24. Varovic D, Larsen S, Grgic J. Heavy or light: is muscle fiber growth load-specific? A systematic review and meta-regression. *Front Physiol.* 2026;17:1953601. [PubMed](https://pubmed.ncbi.nlm.nih.gov/42903128/)
25. Whisenant MJ, Panton LB, East WB, Broeder CE. Validation of submaximal prediction equations for the 1 repetition maximum bench press test on a group of collegiate football players. *J Strength Cond Res.* 2003;17(2):221–227. [PubMed](https://pubmed.ncbi.nlm.nih.gov/12741856/)
26. A Critical Appraisal of Using Barbell Velocity Data to Regulate Training. *J Strength Cond Res.* 2025. [PubMed](https://pubmed.ncbi.nlm.nih.gov/39977021/) — citada solo para señalar límites del VBT.

*Epley (1985) no es una publicación revisada por pares; la fórmula se cita aquí en su forma estándar y su validez se respalda indirectamente en [25].*
