# Emulador y entorno de pruebas

> Cómo levantar un Android liviano en Windows para probar GymApp sin teléfono, cómo sacar capturas y cómo cargar datos de demo.
> Última actualización: **2026-11-28**

## 1. Resumen

| Pieza | Elección | Motivo |
| --- | --- | --- |
| CLI | **Android CLI** (`cmdline-tools/latest/bin/android.exe`) | comandos pensados para agentes: `emulator`, `run`, `install`, `input`, `screen`, `layout` |
| Aceleración | **AEHD 2.2** (Android Emulator Hypervisor Driver) | funciona sin Hyper-V; requiere UAC una vez |
| AVD para capturas | **`medium_phone`** | imagen AOSP `default` **API 35** (`system-images;android-35;default;x86_64`), 1080x2400: **renderiza píxeles**. Es el que existe hoy en esta máquina (ver §11). |
| AVD sólo UI tree | `gym_atd` (si se recrea) | imagen AOSP **ATD**: arranca rápido pero **no genera píxeles** (ver §6) |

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
# 1. compilar y tests (flavor dev para probar con datos demo)
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleDevDebug

# 2. instalar en emulador (GymApp Dev, se puede borrar/regenerar)
adb -s emulator-5554 install -r app\build\outputs\apk\dev\debug\app-dev-debug.apk

# 3. datos demo: se siembran solos al primer arranque del flavor dev
#    (Ajustes -> Datos demo: regenerar / vaciar historial)
# 4. abrir
adb -s emulator-5554 shell am start -n com.gymapp.dev/com.gymapp.MainActivity

# 5. capturar / automatizar
adb -s emulator-5554 shell input tap <x> <y>
```

## 9. Datos de demo

En el flavor **dev** ya no hace falta script: la app arranca limpia (sólo catálogo) y **Ajustes → Datos dummies** permite *Cargar datos dummies* (rutinas + grupos + 6 semanas de historial) o *Dejar todo limpio*. Para generar la base desde cero afuera de la app queda el script `tools/dev/seed_demo_data.py` (opcional).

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
| Sesión activa (pills nuevas + RIR) | `docs/img/sesion-activa.png` |
| Sesión con calentamiento separado | `docs/img/sesion-calentamiento.png` |
| Ajustes de entrenamiento (toggles) | `docs/img/ajustes-entrenamiento.png` |
| Historial con multi-gráfico | `docs/img/historial-graficos.png` |
| Detalle de ejercicio con gráfico | `docs/img/detalle-ejercicio.png` |

## 11. Entorno real usado el 2026-11-28 (segunda tanda)

En esta máquina el entorno de §3-§5 estaba incompleto: no estaban instalados el paquete `emulator` ni la imagen de API 33, y no existía ningún AVD. Esto es lo que funcionó, de cero a E2E.

### 11.1 Instalar emulador e imagen (sin sdkmanager desde PowerShell)

`sdkmanager.bat` se ejecuta vía cmd.exe y el `;` del path del paquete se parte: falla con `Package system-images not found`. Hay que usar el CLI oficial (`android.exe`, binario nativo):

```powershell
$sdk = $env:ANDROID_HOME
$cli = "$sdk\cmdline-tools\latest\bin\android.exe"
& $cli sdk install "emulator"
& $cli sdk install "system-images;android-35;default;x86_64"
```

Descarga ~1.1 GB + ~1.7 GB. El **AEHD 2.2 ya estaba instalado y RUNNING** (`sc query aehd`), así que no hizo falta UAC.

### 11.2 Crear y arrancar el AVD

```powershell
& $cli emulator create medium_phone      # perfil 1080x2400
& $cli emulator list
# arrancar headless; el comando vuelve cuando el device está listo (~2-4 min)
& $cli emulator start --headless --cold medium_phone   # correr como job en background
adb devices                                            # emulator-5554  device
adb -s emulator-5554 shell getprop sys.boot_completed  # 1 = listo
adb -s emulator-5554 shell wm size                     # Physical size: 1080x2400
```

Log del emulador: `%USERPROFILE%\.android\medium_phone\emulator.log`. Para apagar: `& $cli emulator stop medium_phone` o `adb -s emulator-5554 emu kill`.

### 11.3 Automatización con android CLI (mejor que taps por coordenadas)

```powershell
$dev = "emulator-5554"
& $cli layout --device $dev --flat -o out.json            # árbol de UI a JSON (--flat = lista)
& $cli input tap  --device $dev "text=Iniciar"           # selectores: text=, desc=, id=, clz=
& $cli input tap  --device $dev "desc=Completar serie"
& $cli input text --device $dev "60" "clz=android.widget.EditText" --match=first
& $cli input tap  --device $dev "text=+ Serie" --match=first
& $cli screen capture --device $dev -o shot.png
```

Pitfalls encontrados (todos durante esta prueba):

- Los selectores se parsean por coma: un texto con coma (`Historial, Volumen y Gráficos`) rompe con `missing '=' or ':'`. Usar un fragmento sin coma (`text=Historial`).
- El match de texto es por subcadena y case-insensitive: `text=Ejercicios` también matchea `Leg Day • 5 ejercicios`. Usar fragmento más específico, `--match=first` o coordenadas.
- Más de un match sin `--match` devuelve `multiple_matches` y **no** toca nada (útil para detectar ambigüedad).
- Al abrir el teclado, Compose redimensiona la pantalla y los taps por coordenadas caen en otro lado. Preferir selectores; para cerrar el IME usar `keyevent 4` solo si el teclado está abierto.
- Después de cambiar de pantalla esperar 1.5-3 s: los `layout` intermedios pueden devolver solo la barra de estado.
- Para textos repetidos (filas de cards) parsear `bounds`/`center` del JSON y tocar por coordenada con `adb shell input tap x y`.
- Las pills nuevas tienen `contentDescription` (`Marcar/Quitar calentamiento`, `Serie anterior/siguiente`, `Bajar/Subir RIR`) justamente para que `desc=` sea único y para TalkBack.

### 11.4 Copiar la DB y verificar migraciones

```powershell
adb -s emulator-5554 shell am force-stop com.gymapp
cmd /c "adb -s emulator-5554 exec-out run-as com.gymapp cat databases/gymapp.db > db.db"
# con la app abierta hay que copiar también gymapp.db-wal y gymapp.db-shm al mismo directorio
python tools/e2e/check_migration.py db.db
```

Test de migración **4→5** hecho en esta máquina:

1. `git worktree add C:\Users\Francisco\Documents\Github\gym-app-v4 HEAD` (HEAD todavía tenía DB v4), copiar `local.properties` y `gradlew assembleDebug`.
2. Instalar ese APK, completar onboarding y una sesión con 1 serie efectiva y 1 de calentamiento.
3. Instalar el APK nuevo con `adb install -r` (sin desinstalar) y abrir: no crashea y conserva datos.
4. `check_migration.py` sobre la DB migrada: `user_version=5`, columnas nuevas, toggles en 1, `warmupSets=0` en rutinas viejas, series y volumen intactos.
5. `git worktree remove --force C:\Users\Francisco\Documents\Github\gym-app-v4`.

### 11.5 Si no existe ningún AVD

Recrear con `& $cli emulator create medium_phone` (o `small_phone`). La app corre igual en API 33-35; si se quiere la imagen de API 33 original: `& $cli sdk install "system-images;android-33;default;x86_64"` y crear el AVD con el perfil que corresponda.

## 12. Limitaciones

- El AVD ATD no sirve para capturas; sólo para tests de estructura/UI Automator.
- Los formatos de fecha del Historial usan el locale del sistema; un emulador en inglés muestra "Thu, Nov 26".
- `android device remote` (dispositivos en la nube) requiere login de Google y un proyecto de Cloud; no está configurado.
- La sincronización entre PCs es por Syncthing de toda la carpeta `Documents/Github`; no reemplaza un commit/push de git.
