# Funcionalidades

Lista completa de lo que hace la app. Para el estado técnico ver [PROYECTO.md](PROYECTO.md); para el roadmap, [ROADMAP.md](ROADMAP.md).

- **Rutinas:** 6 rutinas sembradas (Push, Pull, Piernas, Full Body, Push B, Pull B) + pantalla de gestión (editar, vaciar, borrar) y builder con orden manual o recomendado.
- **Logging rápido en vivo:** Ejercicio actual en card grande con timer a la izquierda, serie actual, peso/reps actuales y anteriores (última sesión + serie anterior de la misma sesión), carrusel de ejercicios hechos/actuales/siguientes y reordenamiento automático según el orden real de ejecución.
- **Comparación con la sesión anterior:** avisos de "distinto orden", "no estaba en la sesión anterior" y "reemplaza a / la última vez se hizo ...".
- **Sets:** calentamiento/aproximación/trabajo, fallo, RIR, RM manual, check verde de serie completada, suma/borrado de series, PREV.
- **Sesión por serie:** `Serie X de Y` (calentamientos numerados aparte), `Serie anterior`, modo calentamiento, OK que avanza, botón `+ Serie` explícito, RIR con chips y valor aprendido.
- **Calentamientos recordados:** las series de calentamiento de cada ejercicio se replican en la sesión siguiente (configurable y editable por rutina desde el builder).
- **Calentamiento automático:** rampa 45/70/85 % (compuestos) o 55 % (aislados) al iniciar la sesión, redondeada al escalón real del equipo.
- **Sobrecarga progresiva asistida:** doble progresión por ejercicio (reps primero; al tope del rango sube peso), sugerencia con `Usar`, precarga de la sesión anterior y config de barra/escalones.
- **Backup:** exportar/importar toda la base en JSON versionado desde Ajustes.
- **Semana real:** si te salteás una sesión, la app pregunta si no fuiste o te olvidaste y ofrece 3 planes de recuperación; si repetís un orden distinto avisa y ofrece guardarlo; los reemplazos repetidos se pueden hacer permanentes.
- **Inteligencia de rutina:** avisos de redundancia/cobertura por patrón y ángulo (con explicación), récords con festejo configurable, volumen semanal por músculo y sugerencia de descarga.
- **Comodidad:** modo sesión corta (30 min) y notificación de descanso con cronómetro y acciones.
- **Rutinas gestionables:** pantalla dedicada para iniciar, editar, vaciar o borrar rutinas sin perder el historial, y semanas de 3/4/5 días para feriados con cambio de grupo activo en un toque.
- **Sesión clara:** la card termina en verde con "Ejercicio terminado" y botones explícitos (siguiente / serie extra), modo calentamiento continuo, peso/reps guía en gris y RIR aprendido.
- **Entreno libre → rutina:** si terminás un entreno libre, te ofrece guardarlo como rutina con los ejercicios y series que hiciste (nombre editable).
- **Sin debug en producción:** simulador de días y datos demo sólo existen en el flavor `dev`; la app principal no muestra nada de debug.
- **Festejo:** récords con el dibujo del equivalente (elefante, lancha, heladera...) y fuegos artificiales, configurable.
- **Resumen final:** volumen total y equivalencia divertida ("levantaste el equivalente a ...").
- **Rest Timer automático:** al completar una serie de trabajo la card pasa a modo descanso (sólo timer, `-15s`, `+15s` y `Saltar descanso`); al saltarlo o terminar avanza a la serie siguiente.
- **Calculadora de discos:** Desglose por lado sobre barra olímpica de 20 kg (`25, 20, 15, 10, 5, 2.5, 1.25 kg`).
- **Historial y PRs:** Resumen de duración, series, volumen total (kg), 1RM estimado (Epley), gráficos por ejercicio con selección múltiple y gráficos también desde rutinas y desde el detalle de cada ejercicio.
- **Catálogo de ejercicios:** 38 ejercicios precargados con búsqueda, filtro por grupo muscular y alta de ejercicios propios.
- **Feedback:** formulario en Ajustes que llega al correo del proyecto; los bugs y las ideas se revisan todos los días.
