# GymApp — Operación y estado actual

> Última actualización: **2026-11-29**. Ver [`PROYECTO.md`](PROYECTO.md) para arquitectura, modelo de datos, reglas de dominio y bitácora completa, y [`ROADMAP.md`](ROADMAP.md) para el backlog.

## 1. Dos apps, dos propósitos

| App | Package | Para qué | Datos al instalar | Actualizar |
| --- | --- | --- | --- | --- |
| **GymApp** (prod) | `com.gymapp` | Uso diario y release pública | Onboarding pendiente; catálogo 38, tus 6 rutinas y grupos 4/5 días; **0 sesiones**. Sin nada de debug. | Obtainium / `adb install -r`: **conserva los datos**. |
| **GymApp Dev** (dev) | `com.gymapp.dev` | Desarrollo y pruebas | **Limpia**: sólo catálogo, sin rutinas ni historial. Tiene el botón **Cargar datos dummies**. | Reinstalar limpiando (ver §2): no importa perder datos. |
Modo dueño: en Ajustes se pega el código secreto y la misma app suma el panel **Features pedidas** y el disparo instantáneo del agente.

Feedback, agente diario, firma y releases: [`FEEDBACK.md`](FEEDBACK.md).

## 2. Comandos

```powershell
# Tests + APKs
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug :app:assembleDevDebug

# Prod: actualizar SIN borrar datos
adb install -r app\build\outputs\apk\prod\debug\app-prod-debug.apk

# Dev: instalar SIEMPRE limpia (borra historial y rutinas)
.\tools\dev\install_dev_clean.ps1                     # usa el primer device
.\tools\dev\install_dev_clean.ps1 -Device emulator-5554
```

Rutas: `app\build\outputs\apk\prod\debug\app-prod-debug.apk` y `app\build\outputs\apk\dev\debug\app-dev-debug.apk`.

## 3. Datos dummies (sólo dev)

En la app dev: **Ajustes → Datos dummies (solo desarrollo)**.

- **Cargar datos dummies**: siembra tus rutinas + grupos 4/5 días + 6 semanas de historial falso (24 sesiones, 468 series, nota y objetivo). Reemplaza el historial anterior.
- **Dejar todo limpio**: borra historial, rutinas y grupos; queda sólo el catálogo (estado de instalación limpia).

El seeding automático de demo ya no corre al abrir: la dev arranca limpia y los datos se cargan a demanda.

## 4. Producción: qué NO tiene

- Nada de debug: *Simulador de días* y *Datos dummies* sólo existen en el flavor dev.
- No tiene historial demo: se inicializa con el onboarding del usuario.

## 5. Datos sembrados en prod

- **38 ejercicios** (ES/EN, GIF, alternativas, slot/plano/metadatos finos).
- **Rutinas**: Push (lunes), Pull (martes), Piernas (jueves), Full Body (viernes), Push B y Pull B (variante de 5 días).
- **Grupos**: *Semana 4 días* (Lun/Mar/Jue/Vie, activo) y *Semana 5 días* (Lun–Vie).
- **Días abiertos** por defecto: lunes a viernes.
- El lunes, al iniciar la rutina, podés reordenar ejercicios con el builder o durante la sesión; al terminar te pregunta si guardar el orden usado.

## 6. Seguridad de datos

- **Prod**: nunca desinstalar. Para actualizar usar `adb install -r` (mismo `applicationId`). Los datos viven en `databases/gymapp.db` dentro del sandbox de la app.
- **Backup**: Ajustes → Backup → Exportar (JSON versionado con `schemaVersion`). Importar reemplaza todo (pide confirmación).
- **Migraciones**: DB v7; cualquier cambio de schema futuro debe agregar una migración nueva (nunca editar una publicada) para no romper los datos reales de prod.
- **Dev**: se puede desinstalar/reinstalar sin consecuencias.

## 7. Verificación de una iteración

1. `:app:testProdDebugUnitTest` (hoy **189 tests**) y ambos `assemble`.
2. E2E en dev (emulador `medium_phone` API 35 headless o el Motorola) siguiendo [`EMULADOR.md`](EMULADOR.md) §8.
3. Capturas nuevas en `docs/img/` y actualizar `PROYECTO.md` (bitácora) y `ROADMAP.md`.
4. Si tocaste prod: `adb install -r` y verificar que el historial sigue (contar filas con `tools/e2e/check_db.py`).

## 8. Estado funcional (resumen)

Sesión por serie con una sola card, OK como único avance, descanso a pantalla completa con saltar, calentamiento como modo + saltar, placeholders grises, RIR aprendido, RM auto/manual, doble progresión, calentamiento automático, día perdido con planes, memoria de orden, sustitutos por defecto, cobertura, récords con festejo, volumen semanal/descarga, sesión corta, notificación de descanso, rutinas editables/vaciables/borrables, semanas 3/4/5 días, entreno libre que se puede guardar como rutina, backup JSON e historial con gráficos.

## 9. Límites conocidos

- Los GIF de 6 ejercicios nuevos reutilizan animaciones parecidas (placeholder).
- El orden sugerido se prueba por dominio; falta la pasada E2E completa de reordenar y finalizar.
- El festejo usa emojis del sistema (no arte propio).
- Borrar una rutina deja `workouts.routineId` huérfano (no rompe nada, sólo no compara por rutina esas sesiones).
- El "Enter" del teclado en REPS todavía no completa la serie; se usa OK.