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

E2E de regresiones: suite Kotlin en el módulo `:e2e`, **13 casos** (13 clases `*Test.kt` con un `@Test` cada una). El total esperado lo deriva `tools/release/gate.ps1` contando `@Test`: nunca está escrito a mano.

### Gate por etapas

Escalera de verificación, de barata a cara. Usá el peldaño más bajo que pruebe el cambio.

| Etapa | Qué hace | Emulador | Wall medido |
| --- | --- | --- | --- |
| `fast` | `:app:testProdDebugUnitTest` + `:app:assembleProdDebug` + `:e2e:assembleDebug` + `:e2e:assembleDebugAndroidTest` | no | **45 s** y **48 s** (daemon caliente, todo up-to-date) |
| `case` | `fast` + instala los 3 APK + corre sólo los casos pedidos | sí | **39-63 s** (1 caso: build incremental + install + `am instrument`) |
| `full` | `fast` + los 13 casos, shardeado si hay más de un AVD | sí | 340 s (3 AVD) / 820 s (1 AVD) |

```powershell
.\tools\release\gate.ps1 -Stage fast                      # cambio chico: unitarios + APKs
.\tools\release\gate.ps1 -Stage case -Cases Issue35Card   # regex sobre las clases *Test.kt
.\tools\release\gate.ps1 -Stage case                      # casos derivados del diff
.\tools\release\gate.ps1 -Stage full                      # obligatorio antes de publicar
```

`-Stage case` sin `-Cases` toma `git diff --name-only --cached` (más `HEAD~1`), lo cruza con `tools/release/cases-map.json` (path → casos, con `-MaxCases 3` por defecto) y corre sólo esos casos. Si ningún archivo del diff está mapeado, corre `fast` y avisa que no hay caso mapeado.

`case` instala con `adb install -r` y corre `am instrument -e class`, no `:e2e:connectedDebugAndroidTest`: esa tarea valida el binario que ya está en el dispositivo (regla en [`reglas-deterministas.md`](reglas-deterministas.md)). Equivalente en Gradle cuando el binario ya es el del repo:

```powershell
.\gradlew.bat :e2e:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.gymapp.e2e.Issue35CardTest
```

Cada corrida agrega una línea a `tools/release/gate-runs.log` con fecha, stage, casos, wall y verde/rojo: es la medición real de cuántos gates se corren por cambio.

Manualmente, sin gate:

```powershell
adb install -r app\build\outputs\apk\prod\debug\app-prod-debug.apk
adb install -r -t e2e\build\outputs\apk\debug\e2e-debug.apk
adb install -r -t e2e\build\outputs\apk\androidTest\debug\e2e-debug-androidTest.apk
adb shell am instrument -w com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner
# Un caso: -e class com.gymapp.e2e.Issue35WarmupTest
# Shards: -e numShards 3 -e shardIndex N (gate con 3 AVD)
```

`:e2e:connectedDebugAndroidTest` corre la suite pero **no instala la APK de la app**: valida el binario que ya está en el dispositivo. Instalar siempre el build actual (lo hace `gate.ps1`).

Tiempos medidos (1 AVD `medium_phone`, headless): `full` 12/12 en **816,9 s** medido antes de que existiera `SmokeTest`; con 13/13 el orden es el mismo (un caso aislado: 40-140 s). Shardeado en 3 AVD ~340 s.

Pruebas de mutación (reintroducir cada bug y exigir rojo real):

```powershell
.\tools\e2e\mutaciones.ps1          # las 7
.\tools\e2e\mutaciones.ps1 -Only 2,3
```

Los artefactos de fallo van a `files/fallos/` dentro del sandbox de **`com.gymapp.e2e`** (el proceso de test no puede escribir en el de `com.gymapp`): dump de nodos + screenshot.

El reporte de las mutaciones queda en `e2e/build/mutaciones.md`.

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

Con el gate por etapas alcanza para lo chico: `.\tools\release\gate.ps1 -Stage fast` (45-48 s) y, si tocaste UI de la sesión o el modelo, `-Stage case -Cases <regex>` (1-3 min). `-Stage full` sigue siendo obligatorio antes de publicar.

1. `:app:testProdDebugUnitTest` (hoy **239 tests**) y ambos `assemble`.
2. E2E en dev (emulador `medium_phone` API 35 headless o el Motorola) siguiendo [`EMULADOR.md`](EMULADOR.md) §8.
3. Capturas nuevas en `docs/img/` y actualizar `PROYECTO.md` (bitácora) y `ROADMAP.md`.
4. Si tocaste prod: `adb install -r` y verificar que el historial sigue (contar filas con `tools/e2e/check_db.py`).

### Verificación de UI antes de publicar

- `LayoutAuditTest` verde en **ES y EN**: audita los textos visibles con fuente normal, 1.0x, 1.3x y 1.5x; ningún texto del contenido real se trunca ni se parte por carácter.
- `E2EBase.assertNoDeadSpace(40 dp, 30%)` en Home, card de sesión e historial: ningún hueco vacío grande dentro de un contenedor.
- Mutaciones de legibilidad y espacios (9 a 13) rojas por el motivo esperado.
- Matriz de escalas: **1080x2400/420dpi** con fuente 1.0x, 1.3x y 1.5x y navegación por gestos.

```powershell
adb shell am instrument -w -e class com.gymapp.e2e.LayoutAuditTest com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner
adb shell settings put system font_scale 1.3   # repetir con 1.0 y 1.5
.\tools\e2e\mutaciones.ps1 -Only 9,10,11,12,13
```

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