# Migración :e2e -> suite UI JVM (Robolectric + Compose + Room in-memory)

Fecha: 2026-12-15. Pedido: "reemplaza TODO y a ver en comparacion como se testea punta a punta".

## Estado
- Los 13 casos de `:e2e` están portados a `app/src/test/java/com/gymapp/ui/e2e/` (12 activos + `LayoutAuditTest` con el mismo `@Ignore` de issue #58 que en `:e2e`).
- La base `RobolectricE2eBase.kt` monta `GymApp` + `GymViewModel` reales sobre `GymDatabase` in-memory, con selectores/acciones Compose semantics, SQL directo contra Room, `relaunchApp()` (ViewModel nuevo sobre la misma DB) y los helpers de legibilidad y dead space portados (en JVM la raíz es la ventana completa de Compose y se descarta el chrome de 96 dp).
- `:e2e` queda intacto: no se borró nada. La decisión de eliminarlo o mantenerlo es de Francisco.
- Causa técnica de los `@Config(qualifiers = "h891dp-xhdpi")` en algunas clases: en Robolectric 4.14.1 un `OutlinedTextField` dentro de `AlertDialog` deja el Recomposer sin idle con el qualifier de ancho `w411dp...` (robolectric #8460). No cambia el flujo ni las aserciones.

## Comandos medidos (Fedora, daemon caliente)

| Comando | Resultado | Wall |
| :--- | :--- | ---: |
| `bash tools/release/gate.sh jvm` | 12 tests activos OK (LayoutAudit skipped) | **60 s** |
| `bash tools/release/gate.sh jvm -c Issue27Test` | 1/1 OK | 11 s |
| `bash tools/release/gate.sh fast` (tests en cache + 3 APKs) | OK | 69 s |
| Referencia `:e2e` anterior: `gate.sh full` 2026-12-14 | 12/12 OK en 3 shards | **557 s** |
| Referencia `:e2e` anterior: `gate.sh case` 2026-12-14 (Issue3032) | 1/1 OK | 61 s |

La suma de ejecución de los 12 casos JVM en la última corrida fue **58,6 s** (media 4,9 s por caso), sin emulador, sin instalar APKs y sin reset por `pm clear`. La suite E2E hacía 557 s en full (media 46,4 s por caso), más los ~65-70 s de build/instalación y la dependencia de emulador.

## Caso por caso

| Caso (mismo nombre en `:e2e` y en `com.gymapp.ui.e2e`) | JVM (última corrida) | Cubre en JVM |
| :--- | ---: | :--- |
| `SmokeTest` | 0,24 s | Home tras estado limpio, legibilidad, dead space |
| `IssueHome19Test` | 0,41 s | Hero "Rutina de Hoy", CTA, sin textos de déficit |
| `Issue2629Test` | 8,79 s | Card sin scroll alto, foco de peso, scrim, Quitar/RIR/Fallo visibles y tapeables; IME simulado con insets de 600 px |
| `Issue27Test` | 2,11 s | Long-press drag real del carrusel, gap compacto, orden persistido tras `relaunchApp()` |
| `Issue285bTest` | 6,83 s | Con/sin calentamientos según preferencia, ejercicio agregado a mitad de sesión, inputs 0/0, CSV de orden registrado como en E2E, Room |
| `Issue3032Test` | 11,45 s | Banner de sugerencia, serie desviada, guardado, resumen y reinicio de rutina |
| `Issue31Test` | 0,90 s | Checkbox "Enviar como idea" en diálogo de ejercicio personalizado, marcable, cierre al confirmar |
| `Issue33Test` | 2,14 s | Crear superserie, ronda OK y OK+plus devuelven foco al primer ejercicio |
| `Issue34Test` | 5,95 s | Drops encadenados sin descanso, header 760/1520 kg, `finishedAt`, drop en Historial |
| `Issue35CardTest` | 0,67 s | Gaps/reparto en dp, piso táctil 48 dp, legibilidad, dead space |
| `Issue35WarmupTest` | 9,00 s | Toggle de calentamiento en sesión, fantasmas en content-desc, notificación de descanso (`rest_timer_v2`), borrado de pendientes con toggle apagado |
| `IssueRestAlarmTest` | 10,06 s | Ramas exacta/fallback con `ShadowAlarmManager`, disparo real de `RestFinishedReceiver`, canal `rest_finished_v2` HIGH con sonido y alarma cancelada |
| `LayoutAuditTest` | skipped | Port completo ES/EN; mismo `@Ignore` de issue #58 (en JVM también falla `ajustes/ES` por franja muerta de 252 dp / 30% lateral) |

## Qué sigue necesitando device (si algo)

- **IssueRestAlarm**: Robolectric no apaga pantalla ni simula `dumpsys power` Asleep, lockscreen visual ni appops reales del sistema. Se cubre el circuito real de negocio (alarma programada, rama exacta vs fallback, receiver, notificación HIGH con sonido, cancelación) con `ShadowAlarmManager` y `NotificationManager`. Validar entrega con pantalla bloqueada/OEM sigue siendo de device.
- **Issue2629**: no existe teclado/Ime del sistema en Robolectric. Se inyectan `WindowInsetsCompat.Type.ime()` (600 px) sobre `AndroidComposeView` y se ejercitan `imePadding`, scrim y límites del campo; la animación/redimensionado real del IME queda para device.
- **Issue35Warmup / notificaciones**: `dumpsys notification` se reemplazó por `NotificationManager` real (notificación activa + canal). No se valida lockscreen/visibilidad visual en pantalla bloqueada.
- **Reset/force-stop**: `pm clear` + onboarding se reemplaza por DB in-memory sembrada y prefs ES/onboarding completo; `am force-stop` se reemplaza por `relaunchApp()` (ViewModel nuevo sobre la misma DB). La muerte real del proceso queda fuera de JVM, pero la persistencia Room sí se verifica.
- **LayoutAudit**: sigue bloqueado por #58 igual que en E2E; no se aflojaron umbrales.

## Gate
- Nuevo stage sin emulador: `bash tools/release/gate.sh jvm [-c regex]`. Sin `-c` y sin diff mapeado corre toda la suite UI JVM; con diff usa el mismo `tools/release/cases-map.json` (los nombres de clase coinciden).
- `gate.sh fast` ya ejecuta esta suite porque vive en `:app:testProdDebugUnitTest`; los stages `case`/`full` de `:e2e` siguen iguales.
