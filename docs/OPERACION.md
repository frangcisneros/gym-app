# GymApp — Operación y estado actual

> Última actualización: **2026-12-06**. Ver [`PROYECTO.md`](PROYECTO.md) para arquitectura, modelo de datos, reglas de dominio y bitácora completa, y [`ROADMAP.md`](ROADMAP.md) para el backlog.

## 1. Una app

| App | Package | Para qué | Datos al instalar | Actualizar |
| --- | --- | --- | --- | --- |
| **GymApp** | `com.gymapp` | Uso diario y release pública | Onboarding pendiente; catálogo 38, tus 6 rutinas y grupos 4/5 días; **0 sesiones**. | Obtainium / `adb install -r`: **conserva los datos**. |

Modo dueño: en Ajustes se pega el código secreto y la misma app suma el panel **Features pedidas** y el disparo instantáneo del agente.

Feedback, agente diario, firma y releases: [`FEEDBACK.md`](FEEDBACK.md).

## 2. Comandos

```powershell
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug
adb install -r app\build\outputs\apk\prod\debug\app-prod-debug.apk
```

Ruta: `app\build\outputs\apk\prod\debug\app-prod-debug.apk`.

E2E de regresiones W8 (los casos de `tools/e2e/cases/`):

```powershell
./gradlew.bat :e2e:connectedDebugAndroidTest   # suite Kotlin (11 casos)
# Tiempo esperado: 11/11 en ~430-560 s con un AVD; ~340 s shardeado en 3 AVD.
```

Los artefactos de fallo van a `tools/e2e/artifacts/` (ignorado por git). `--cases` no falla si no hay casos.

## 3. Datos

Arranca con el catálogo de 38 ejercicios, las 6 rutinas y los grupos 4/5 días, sin historial. El onboarding inicializa el resto y las sesiones se guardan localmente.
## 4. Datos sembrados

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

1. `:app:testProdDebugUnitTest` (hoy **239 tests**) y ambos `assemble`.
2. E2E en dev (emulador `medium_phone` API 35 headless o el Motorola) siguiendo [`EMULADOR.md`](EMULADOR.md) §8.
3. Capturas nuevas en `docs/img/` y actualizar `PROYECTO.md` (bitácora) y `ROADMAP.md`.
4. Si tocaste prod: `adb install -r` y verificar que el historial sigue (contar filas con `tools/e2e/check_db.py`).

## 8. Estado funcional (resumen)

Sesión por serie con una sola card, OK como único avance, descanso a pantalla completa con saltar, calentamiento como modo + saltar, placeholders grises, RIR aprendido, RM auto/manual, doble progresión, calentamiento automático, día perdido con planes, memoria de orden, sustitutos por defecto, cobertura, récords con festejo, volumen semanal/descarga, sesión corta, notificación de descanso, rutinas editables/vaciables/borrables, semanas 3/4/5 días, entreno libre que se puede guardar como rutina, backup JSON e historial con gráficos. En W8 se suman carrusel reordenable por long-press, toggle *Anotar calentamientos*, sugerencia anclada a la sesión, card compacta sobre el teclado y dropset completo (Drop 1/2 sin descanso, visible en historial).

## 9. Límites conocidos

- Los GIF de 6 ejercicios nuevos reutilizan animaciones parecidas (placeholder).
- El reorden del carrusel tiene caso E2E (`issue_27`) y pasó en emulador.
- El festejo usa emojis del sistema (no arte propio).
- Borrar una rutina deja `workouts.routineId` huérfano (no rompe nada, sólo no compara por rutina esas sesiones).
- El "Enter" del teclado en REPS todavía no completa la serie; se usa OK.
- El dropset está completo y con caso E2E (`issue_34.py`).
- `--flow all` deja una deuda del harness legacy en `adaptive`: el caso busca una nota de sesión (`session_notes`) en Historial, que sólo pinta `workouts.notes`; la nota sí se ve en Objetivos/Notas y charts. El gate obligatorio es `--flow workout --cases`.