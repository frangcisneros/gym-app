# GymApp

Tracker de entrenamientos para Android. Offline, sin cuentas y sin publicidad: tus datos viven en tu teléfono.

- Rutinas propias, progresión asistida y calculadora de discos.
- Sesión en vivo con descansos, calentamientos y comparación con la última vez.
- Historial, récords y gráficos.
- Backup exportable en JSON.

## Instalar

1. Instalá [Obtainium](https://github.com/ImranR98/Obtainium).
2. Add App → `https://github.com/frangcisneros/gym-app`.
3. Instalá. Obtainium te avisa cuando hay una versión nueva.

También podés bajar el APK a mano desde [Releases](../../releases).

## Bugs e ideas

Ajustes → **Enviar feedback**. Llega al correo del proyecto y se revisa todos los días.

## Development

Kotlin + Jetpack Compose + Room.

```powershell
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug
```

Arquitectura, entorno, build y operación: [`docs/`](docs/).

## Licencia

MIT
