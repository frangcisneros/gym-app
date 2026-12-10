# GymApp

[Español](#español)

Android workout tracker. 100% offline, no accounts, no ads — your data stays on your phone.

- Custom routines, assisted progression, and plate calculator.
- Live session with rest timer, warm-ups, and last-session comparison.
- History, PRs, and charts.
- JSON backup export.

## Install

**Direct download (always the latest version):** [GymApp.apk](https://github.com/frangcisneros/gym-app/releases/latest/download/GymApp.apk)

For automatic updates, use [Obtainium](https://github.com/ImranR98/Obtainium):

1. Install Obtainium ([direct APK](https://github.com/ImranR98/Obtainium/releases/latest/download/app-release.apk) — universal; or from [the repo](https://github.com/ImranR98/Obtainium)).
2. **Add App** → `https://github.com/frangcisneros/gym-app`.
3. Install. Obtainium notifies you when a new version is out.

Past versions are in [Releases](../../releases).

## Bugs & ideas

In-app **Settings → Send feedback** (reaches the project inbox, checked daily), or open a GitHub Issue.

## Development

Kotlin + Jetpack Compose + Room.

```powershell
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug
```

Architecture, setup, build, and operations: [`docs/`](docs/).

## License

MIT

---

## Español

Tracker de entrenamientos para Android. 100% offline, sin cuentas y sin publicidad: tus datos viven en tu teléfono.

- Rutinas propias, progresión asistida y calculadora de discos.
- Sesión en vivo con descansos, calentamientos y comparación con la última vez.
- Historial, récords y gráficos.
- Backup exportable en JSON.

### Instalar

**Descarga directa (siempre la última versión):** [GymApp.apk](https://github.com/frangcisneros/gym-app/releases/latest/download/GymApp.apk)

Para actualizaciones automáticas, usá [Obtainium](https://github.com/ImranR98/Obtainium):

1. Instalá [Obtainium](https://github.com/ImranR98/Obtainium/releases/latest/download/app-release.apk) (APK directo universal) o desde [el repo](https://github.com/ImranR98/Obtainium).
2. **Add App** → `https://github.com/frangcisneros/gym-app`.
3. Instalá. Obtainium te avisa cuando hay una versión nueva.

Las versiones anteriores están en [Releases](../../releases).

### Bugs e ideas

En la app: **Ajustes → Enviar feedback** (llega al correo del proyecto y se revisa todos los días), o abrí un Issue en GitHub.

### Desarrollo

Kotlin + Jetpack Compose + Room.

```powershell
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug
```

Arquitectura, entorno, build y operación: [`docs/`](docs/).

### Licencia

MIT
