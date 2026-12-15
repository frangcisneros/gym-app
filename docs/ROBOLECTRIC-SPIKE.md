# Spike: tests de UI en JVM (Robolectric + Compose + Room in-memory)

Fecha: 2026-12-15. Prueba aprobada por Francisco.

> **Superado:** la migración completa de los 13 casos, la comparación punta a punta y la suite oficial están en [`UI-JVM-MIGRATION.md`](UI-JVM-MIGRATION.md). La suite UI JVM (`bash tools/release/gate.sh jvm`) es la suite principal; `:e2e` queda como legacy de device sin decisión de borrado.

## Qué agrega
- `app/src/test/java/com/gymapp/ui/RobolectricUiHarnessTest.kt`: harness Robolectric (SDK 35, RNG nativo) con `createAndroidComposeRule<ComponentActivity>()`, Room in-memory (`GymDatabase`) y `GymViewModel` real.
- Dos casos portados como prueba:
  - `homeUsuarioNuevoSinDeficit`: Home ("Rutina de Hoy" + CTA) sin textos de déficit (#19).
  - `cardActivaCompletaSerieYPersisteEnRoom`: inicia rutina desde Home, omite la hoja "Antes de arrancar", valida la card activa ("Alternativa"/"Completar serie"), completa una serie, verifica `isCompleted`/`completedAt` en Room y el descanso ("Saltar descanso") (#35).
- Dependencias en `gradle/libs.versions.toml` y `app/build.gradle.kts`: Robolectric 4.14.1, `androidx.test:core-ktx`, `androidx.test.ext:junit`, `ui-test-junit4`, `ui-test-manifest` (debug) y `testOptions.unitTests.isIncludeAndroidResources = true`.

## Comando y tiempos medidos (Fedora, daemon caliente)
- Dos tests, forzando ejecución sin caché de build:
  `./gradlew :app:cleanTestProdDebugUnitTest :app:testProdDebugUnitTest --tests 'com.gymapp.ui.RobolectricUiHarnessTest' --offline -q --no-build-cache`
  -> **11,7 s wall** (JUnit: card 8,9 s; home 0,29 s).
- Primera corrida (compilando test nuevo): **25,9 s wall**.
- `bash tools/release/gate.sh fast` (unitarios + 3 APKs): **70 s wall** con el rebuild inicial tras tocar Gradle (antes 9–21 s en caliente).
- Referencia E2E actual: un caso en device ~16 s + reset/instalación; suite completa ~10 min.

## Qué falta para migrar el resto
1. Reemplazar los helpers de UiAutomator (`nodes()`, `anyMatch`, `awaitWorkoutCard`, scrolls) por selectores/acciones de Compose semantics (`onNodeWithText/ContentDescription`, `performScrollTo`, `waitUntil`).
2. Reutilizar el seed del E2E (o un fixture compartido de DB in-memory) y fake del reloj/scheduler para los casos de fecha (#19, descanso/alarma, #34, #27, #31, #3032).
3. Casos de notificación/alarma (#35 warmup, #RestAlarm) necesitan sombras de `AlarmManager`/`NotificationManager` o separar aserción de UI y de estado persistido.
4. Medir layout real en Robolectric (`boundsInRoot` en dp) para portar `LayoutAuditTest` e `Issue35CardTest`; validar que la densidad/fuente configurada en `@Config(qualifiers=...)` reproduzca los umbrales.
5. Decidir si los nuevos tests viven en `:app` (como este spike) o en un módulo/paquete `ui-test` propio; y sumar un stage del gate para que corran siempre en paralelo sin emulador.
