# Emulador y entorno de pruebas

> Cómo levantar un Android liviano en Windows para probar GymApp sin teléfono, cómo sacar capturas y cómo cargar datos de demo.
> Última actualización: **2026-11-28**

## 1. Resumen

| Pieza | Elección | Motivo |
| --- | --- | --- |
| CLI | **Android CLI** (`cmdline-tools/latest/bin/android.exe`) | comandos pensados para agentes: `emulator`, `run`, `install`, `input`, `screen`, `layout` |
| Aceleración | **AEHD 2.2** (Android Emulator Hypervisor Driver) | funciona sin Hyper-V; requiere UAC una vez |
| AVD para capturas | **`gym_default`** | imagen AOSP `default` API 33: sin Google, liviana y **renderiza píxeles** |
| AVD sólo UI tree | **`gym_atd`** | imagen AOSP **ATD**: arranca rápido pero **no genera píxeles** (ver §6) |

## 2. Requisitos

- Windows 10/11 con virtualización habilitada en BIOS.
- Android SDK (`ANDROID_HOME` o `local.properties`).
- JDK 21 (lo usa Gradle; `avdmanager` necesita `java` en PATH).
- Permisos de administrador **sólo** para instalar AEHD.

## 3. Instalación de aceleración (una vez)

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
& "$sdk\cmdline-tools\latest\bin\android.exe" sdk install "extras;google;Android_Emulator_Hypervisor_Driver"
Start-Process "$sdk\extras\google\Android_Emulator_Hypervisor_Driver\silent_install.bat" -Verb RunAs -Wait
& "$sdk\emulator\emulator.exe" -accel-check
# esperado: AEHD (version 2.2) is installed and usable.
```

Si `-accel-check` falla:

```powershell
sc query aehd          # debe estar RUNNING
```

## 4. Crear el AVD `gym_default`

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
& "$sdk\cmdline-tools\latest\bin\android.exe" sdk install "system-images;android-33;default;x86_64"
```

Luego crear `%USERPROFILE%\.android\avd\gym_default.ini`:

```ini
avd.ini.encoding=UTF-8
path=C:\Users\Francisco\.android/avd/gym_default.avd
path.rel=avd/gym_default.avd
target=android-33
```

y `%USERPROFILE%\.android\avd\gym_default.avd\config.ini` con los valores clave:

```ini
AvdId=Gym_Default
PlayStore.enabled=false
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=1792
hw.lcd.width=1080
hw.lcd.height=2400
hw.lcd.density=420
hw.keyboard=yes
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader
image.sysdir.1=system-images/android-33/default/x86_64/
tag.id=default
tag.display=Default Android System Image
target=android-33
```

> Crear el AVD copiando la config de otro existente es lo más simple. Evitar `avdmanager` desde PowerShell/cmd: el `;` del package path se parte en varios argumentos. Si se usa, escapar o invocar desde un wrapper.

Verificar:

```powershell
& "$env:ANDROID_HOME\emulator\emulator.exe" -list-avds
```

## 5. Arrancar, esperar y apagar

Arrancar **desprendido** y con logs a archivo (no bloquear el shell):

```powershell
Start-Process "$env:ANDROID_HOME\emulator\emulator.exe" `
  -ArgumentList '@gym_default','-qt-hide-window','-no-audio','-no-boot-anim','-no-snapshot-load','-gpu','swiftshader' `
  -RedirectStandardOutput "$env:TEMP\emu.log" -RedirectStandardError "$env:TEMP\emu.err"

# esperar boot
adb wait-for-device
adb shell getprop sys.boot_completed   # 1 = listo
```

Apagar:

```powershell
adb -s emulator-5554 emu kill
```

> **No** usar `android emulator start` en segundo plano dentro de un shell del agente: el comando puede quedar esperando aunque el emulador ya arrancó, y el proceso retiene el pipe. Con `Start-Process` + logs redirigidos no pasa.

## 6. Problemas conocidos y solución

| Síntoma | Causa | Solución |
| --- | --- | --- |
| `screencap` devuelve PNG negro (siempre ~15 KB) | imagen **ATD** desactiva el render por hardware; Google no soporta screenshot tests en ATD | usar `gym_default` (imagen `default`) |
| El emulador no arranca: "x86_64 emulation requires hardware acceleration" | falta AEHD/WHPX | instalar AEHD (§3) |
| El emulador arranca pero el comando queda colgado | `android emulator start` esperando con el pipe abierto | matar el proceso / usar `Start-Process` desprendido |
| Captura negra en el teléfono | pantalla bloqueada o capa segura | desbloquear y usar `adb exec-out screencap -p` (ver §7) |
| `adb` responde "more than one device" | teléfono + emulador conectados | pasar siempre `-s <serial>` (`emulator-5554` o la IP del teléfono) |
| Colores/GPU raros | modos viejos (`swiftshader_indirect`, `guest`, `angle_indirect`) deprecados en emulador 36.4.9+ | usar `-gpu swiftshader` o `-gpu swangle` |

## 7. Capturas y árbol de UI

Emulador:

```powershell
adb -s emulator-5554 shell screencap -p /sdcard/shot.png
adb -s emulator-5554 pull /sdcard/shot.png shot.png
```

Teléfono (binary-safe en Windows):

```powershell
cmd /c "adb -s 192.168.1.98:33323 exec-out screencap -p > shot.png"
```

> En Windows, redirigir con `>` desde PowerShell puede corromper el PNG. Usar `cmd /c` o `exec-out` con volcado binario.

Árbol de UI (sirve incluso cuando la captura falla):

```powershell
adb -s emulator-5554 shell uiautomator dump /sdcard/ui.xml
adb -s emulator-5554 pull /sdcard/ui.xml ui.xml
```

## 8. Flujo de prueba completo

```powershell
# 1. compilar y tests
.\gradlew.bat testDebugUnitTest assembleDebug

# 2. instalar en emulador
adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk

# 3. datos demo (opcional; ver §9)
# 4. abrir
adb -s emulator-5554 shell am start -n com.gymapp/.MainActivity

# 5. capturar / automatizar
adb -s emulator-5554 shell input tap <x> <y>
```

## 9. Datos de demo

Script: `tools/dev/seed_demo_data.py`.

Genera 6 semanas de Push/Pull/Leg + Pecho+Tríceps con:
- progresión de pesos (gráficos con 6 puntos),
- una sesión con **orden distinto**,
- una sesión con **sustitución** (`replacedFromExerciseId`),
- última sesión de pecho **sin tríceps** (para el aviso "no estaba en la sesión anterior").

Uso:

```powershell
adb -s emulator-5554 shell am force-stop com.gymapp
cmd /c "adb -s emulator-5554 exec-out run-as com.gymapp cat databases/gymapp.db > gymapp.db"
python tools/dev/seed_demo_data.py gymapp.db 4   # 4 = forzar "Pecho + Tríceps" hoy
adb -s emulator-5554 push gymapp.db /data/local/tmp/gymapp.db
adb -s emulator-5554 shell "run-as com.gymapp cp /data/local/tmp/gymapp.db databases/gymapp.db"
adb -s emulator-5554 shell "run-as com.gymapp rm -f databases/gymapp.db-wal databases/gymapp.db-shm"
```

> Esto **borra** las sesiones anteriores de la base. Hacer backup antes si hay datos reales.

## 10. Evidencia visual

| Pantalla | Archivo |
| --- | --- |
| Sesión activa (pills) | `docs/img/sesion-activa.png` |
| Historial con multi-gráfico | `docs/img/historial-graficos.png` |
| Detalle de ejercicio con gráfico | `docs/img/detalle-ejercicio.png` |

## 11. Limitaciones

- El AVD ATD no sirve para capturas; sólo para tests de estructura/UI Automator.
- Los formatos de fecha del Historial usan el locale del sistema; un emulador en inglés muestra "Thu, Nov 26".
- `android device remote` (dispositivos en la nube) requiere login de Google y un proyecto de Cloud; no está configurado.
- La sincronización entre PCs es por Syncthing de toda la carpeta `Documents/Github`; no reemplaza un commit/push de git.
