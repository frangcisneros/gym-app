# GymApp (Open-Source Android Workout Tracker MVP)

Tracker de entrenamientos offline-first para Android inspirado en Hevy, con licencia MIT.

## Stack Elegido

- **Lenguaje y UI:** Kotlin + Jetpack Compose + Material 3 (nativo Android, 60/120 FPS, sin puente JS/WebView).
- **Persistencia local:** Room (SQLite compilado en C, consultas tipadas en tiempo de compilación vía KSP).
- **Concurrencia:** Kotlin Coroutines + StateFlow.

> ¿Por qué no Rust puro para UI? En Android, el motor de UI del sistema y el hardware rendering viven sobre Kotlin/Compose; usar Rust para la UI agrega fricción de FFI sin mejorar la fluidez. Rust encaja bien más adelante si necesitás compartir lógica compleja multiplataforma (por ejemplo, sync/criptografía vía UniFFI).

## Funcionalidades del MVP

- **Rutinas:** 2 rutinas iniciales (*Push Day*, *Pull Day*) + creación y borrado de rutinas personalizadas.
- **Logging rápido en vivo:** Timer de sesión, columna `PREV` con la última sesión registrada, sets de calentamiento (`W`) vs trabajo, check verde de serie completada, suma/resta/borrado de series.
- **Rest Timer automático:** Arranca al completar una serie de trabajo (no en calentamiento), con botones `-15s`, `+15s` y `Skip`.
- **Calculadora de discos:** Desglose por lado sobre barra olímpica de 20 kg (`25, 20, 15, 10, 5, 2.5, 1.25 kg`).
- **Historial y PRs:** Resumen de duración, series, volumen total (kg) y 1RM estimado (Epley) por ejercicio.
- **Catálogo de ejercicios:** ~20 ejercicios precargados con búsqueda, filtro por grupo muscular y alta de ejercicios propios.

## Build y Tests

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

El APK debug se genera en `app\build\outputs\apk\debug\app-debug.apk`.

Instalar en un teléfono Android conectado por USB (depuración USB activada):

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Licencia

[MIT](LICENSE)
