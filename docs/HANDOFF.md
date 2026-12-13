# Handoff — estado al cerrar la sesión de 0.3.10

Fecha: 2026-12-13. Rama `main` en `5bbbf81`, pusheada. `version.txt` 0.3.10, tag `v0.3.10` y release publicada.

## Publicado

- Release `v0.3.10`: asset `GymApp.apk`, 3.965.584 bytes, SHA256 `513837add65c8eb7fe408b400771f4457dc16e6db54276292bbbd9126d2e15fb` (coincide con el APK firmado local y con el digest de GitHub).
- `https://github.com/frangcisneros/gym-app/releases/latest/download/GymApp.apk` → 302 a `/download/v0.3.10/GymApp.apk` → 200, mismo tamaño. `apkanalyzer`: version-name 0.3.10, version-code 310.
- El gate completo **no** fue condición para publicar (pedido explícito de Francisco). Se corrió después y quedó rojo: ver abajo.

## Qué entró en 0.3.10

- Card de la serie activa con reparto dinámico por filas (`CardRowPlan.kt`, Kotlin puro): peso por fila, piso táctil 48 dp, sobrante solo a filas que estiran, compactación por prioridad 1 → 3 → 2 → 4.
- Header de sesión legible: stats en un nodo de 379,4 × 27,0 dp (antes 31,2 × 243,4 dp partido por carácter); iconos + `Descartar` + `Finalizar` completos, 48 dp, sin hueco al costado.
- Nombres de ejercicio completos en card y carrusel (3 líneas, la card crece). Peor caso ES "Extensión de Tríceps sobre la Cabeza (Soga)".
- Reparto válido a 1.0x, 1.3x y 1.5x (medido).
- E2E: `CardRowPlanTest` (7 tests JVM), `Issue35CardTest` con alto por fila + piso táctil + aire + reparto, helpers `assertTextsLegible` / `assertTextUnico` / `assertNoDeadSpace` en `E2EBase`, `LayoutAuditTest` nuevo (ES/EN), taps resilientes.
- Mutaciones: 13 en `tools/e2e/mutaciones.ps1` (8 previas verdes + 5 nuevas de legibilidad/huecos escritas, no corridas en device).
- Docs: reglas de reparto, legibilidad y espacios muertos en `docs/reglas-deterministas.md`; sección de verificación de UI en `docs/OPERACION.md`; sección 21 en `docs/PROYECTO.md`.

## Gate posterior (rojo, va a 0.3.11)

Corrida en `emulator-5554` (1080x2400, 420dpi, font 1.3, gestos), single shard, 276 s:

| Caso | Resultado |
|---|---|
| Issue2629Test, Issue27Test, Issue31Test | OK |
| Issue285bTest | ROJO — "Tras el hook no se llegó a Home" y el dump muestra el onboarding en **inglés** |
| Issue3032Test | ROJO — "No hay serie incompleta en la sesión activa" (el caso venía fallando de forma intermitente en corridas completas) |
| Issue33Test | ROJO — `INSTRUMENTATION_RESULT: shortMsg=Process crashed` (crash del proceso, no assert) |
| Resto | no llegó a correr (el gate corta al cerrar el shard) |

## Pendiente para 0.3.11

1. Investigar los tres rojos del gate (hook de `Issue285b` con idioma EN, flujo de `Issue3032`, crash en `Issue33`).
2. `LayoutAuditTest` nunca se corrió completo en device: cubre ~20 pantallas en ES y EN, y sus umbrales (40 dp / 30 %) están sin calibrar contra pantallas reales.
3. Legibilidad fuera de la sesión: se corrigieron Home, Historial (records y detalle), Ajustes (equipamiento), detalle de ejercicio y un par más, pero la auditoría completa de W2 quedó **cancelada** por el corte de alcance; `RoutineBuilderScreen.kt`, `ExercisesScreen.kt` y `ProgressChart.kt` no se revisaron.
4. Mutaciones 9–13: bloques validados con `-DryRun` pero sin corrida real en device.
5. `CardRowPlanTest` no fija el orden de compactación 1 → 3 → 2 → 4 (el verificador lo marcó): agregar un test que lo ate.

## Comandos

```powershell
# unitarios y build rápido
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug --offline -q
# caso de la card en device (una sola AVD)
adb -s emulator-5554 install -r -t app\build\outputs\apk\prod\debug\app-prod-debug.apk
adb -s emulator-5554 install -r -t e2e\build\outputs\apk\debug\e2e-debug.apk
adb -s emulator-5554 install -r -t e2e\build\outputs\apk\androidTest\debug\e2e-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w -e class com.gymapp.e2e.Issue35CardTest com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner
# suite completa
.\tools\release\gate.ps1
```

## Riesgos abiertos

- El reparto se calibró con el AVD 1080x2400/420dpi; en pantallas más bajas el plan cae a la cadena de compactación (documentada) y no hay medición.
- Los umbrales de `assertNoDeadSpace` (40 dp de alto, 30 % del ancho) son heurísticos: excluyen la barra superior (96 dp) y permiten estados vacíos; falta pasarlos por las ~20 pantallas del audit test.
- El caso `Issue3032` es intermitente en corridas completas desde antes de 0.3.10 (se reprodujo con 12/12 y con 11/12 en distintas corridas).