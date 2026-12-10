param(
    [string]$AdbPath = "adb",
    [switch]$SkipE2E
)
$ErrorActionPreference = "Stop"
Set-Location (Resolve-Path "$PSScriptRoot\..\..")

# 1) Unitarios + APK debug que instala el harness E2E.
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug
if ($LASTEXITCODE -ne 0) { throw "Fallaron los unitarios o el build debug: el gate no pasa." }

if ($SkipE2E) {
    Write-Warning "[GATE] E2E OMITIDO POR PEDIDO MANUAL (-SkipE2E)"
    Write-Host "[GATE] OK unit + build debug (E2E omitido por -SkipE2E)"
    exit 0
}

# 2) Tiene que haber un device ADB conectado. Nunca se salta en silencio.
$devicesOut = $null
try {
    $devicesOut = & $AdbPath devices 2>&1
} catch {
    throw "Sin emulador/dispositivo ADB: el gate E2E no se puede correr. Conectá un emulador (docs/EMULADOR.md) y reintentá. No se publica sin E2E."
}
if ($LASTEXITCODE -ne 0) {
    throw "Sin emulador/dispositivo ADB: el gate E2E no se puede correr. Conectá un emulador (docs/EMULADOR.md) y reintentá. No se publica sin E2E."
}
$deviceLines = @($devicesOut | ForEach-Object { "$_".Trim() } | Where-Object { $_ -match '^\S+\s+device$' })
if ($deviceLines.Count -eq 0) {
    throw "Sin emulador/dispositivo ADB: el gate E2E no se puede correr. Conectá un emulador (docs/EMULADOR.md) y reintentá. No se publica sin E2E."
}

# 'device' no garantiza un sistema listo para UIAutomator (un emulador recien booteado
# puede tener SystemUI en ANR): esperar boot completo y package manager.
$bootCompleted = ""
for ($i = 0; $i -lt 60; $i++) {
    $bootCompleted = (& $AdbPath shell getprop sys.boot_completed 2>$null | Out-String).Trim()
    if ($bootCompleted -eq "1") { break }
    Start-Sleep -Seconds 2
}
if ($bootCompleted -ne "1") {
    throw "El dispositivo ADB no termino de bootear (sys.boot_completed=$bootCompleted): no se publica sin E2E."
}
$pmReady = (& $AdbPath shell pm path android 2>$null | Out-String).Trim()
if (-not $pmReady) { throw "El package manager del dispositivo no responde: no se publica sin E2E." }

# 3) E2E real. Un caso rojo corta la publicación.
$apk = "app\build\outputs\apk\prod\debug\app-prod-debug.apk"
if (-not (Test-Path $apk)) { throw "No se generó ${apk}: el gate no puede correr E2E." }
# Un gate sin casos no es un gate: no puede publicarse sin E2E real.
$caseFiles = @(Get-ChildItem "tools/e2e/cases/issue*.py" -File -ErrorAction SilentlyContinue)
if ($caseFiles.Count -eq 0) { throw "No hay casos E2E en tools/e2e/cases: no se publica sin casos." }
# --fresh limpia la app antes del flow base: el gate no puede depender del estado del emulador.
$e2eOut = & python tools/e2e/adb_e2e_verify.py --fresh --cases --flow workout --apk $apk 2>&1 | Tee-Object -Variable e2eTranscript
if ($LASTEXITCODE -ne 0) {
    $e2eTranscript | ForEach-Object { Write-Host $_ }
    throw "E2E rojo: no se publica."
}
# Todos los casos descubiertos tienen que haber pasado: un caso salteado no puede dar verde.
$passCount = @($e2eTranscript | Select-String -Pattern '^\[PASS\] Case ').Count
if ($passCount -ne $caseFiles.Count) {
    $e2eTranscript | ForEach-Object { Write-Host $_ }
    throw "E2E reporto $passCount de $($caseFiles.Count) casos: no se publica."
}

# Evidencia en el log de la publicacion: si el gate pasa, los [PASS] no se veian.
$e2eTranscript | Where-Object { $_ -match '^\[(PASS|CASE|E2E)' } | ForEach-Object { Write-Host $_ }

Write-Host "[GATE] OK unit + build + E2E"
