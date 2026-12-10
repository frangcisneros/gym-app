param(
    [string]$AdbPath = "adb",
    [switch]$SkipE2E
)
$ErrorActionPreference = "Stop"
Set-Location (Resolve-Path "$PSScriptRoot\..\..")

# 1) Unitarios + APK debug que instala el harness E2E.
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug :e2e:assembleDebug :e2e:assembleDebugAndroidTest
if ($LASTEXITCODE -ne 0) { throw "Fallaron los unitarios o el build debug: el gate no pasa." }

if ($SkipE2E) {
    Write-Warning "[GATE] E2E OMITIDO POR PEDIDO MANUAL (-SkipE2E)"
    Write-Host "[GATE] OK unit + build debug (E2E omitido por -SkipE2E)"
    exit 0
}

# 2) Tiene que haber al menos un device ADB. Nunca se salta en silencio.
$devicesOut = $null
try {
    $devicesOut = & $AdbPath devices 2>&1
} catch {
    throw "Sin emulador/dispositivo ADB: el gate E2E no se puede correr. Conecta un emulador (docs/EMULADOR.md) y reintenta. No se publica sin E2E."
}
if ($LASTEXITCODE -ne 0) {
    throw "Sin emulador/dispositivo ADB: el gate E2E no se puede correr. Conecta un emulador (docs/EMULADOR.md) y reintenta. No se publica sin E2E."
}
$deviceLines = @($devicesOut | ForEach-Object { "$_".Trim() } | Where-Object { $_ -match '^\S+\s+device$' })
if ($deviceLines.Count -eq 0) {
    throw "Sin emulador/dispositivo ADB: el gate E2E no se puede correr. Conecta un emulador (docs/EMULADOR.md) y reintenta. No se publica sin E2E."
}
$deviceSerials = @($deviceLines | ForEach-Object { ($_ -split '\s+')[0] })

# 'device' no garantiza un sistema listo para UIAutomator: esperar boot y package manager.
foreach ($serial in $deviceSerials) {
    $bootCompleted = ""
    for ($i = 0; $i -lt 60; $i++) {
        $bootCompleted = (& $AdbPath -s $serial shell getprop sys.boot_completed 2>$null | Out-String).Trim()
        if ($bootCompleted -eq "1") { break }
        Start-Sleep -Seconds 2
    }
    if ($bootCompleted -ne "1") {
        throw "El dispositivo $serial no termino de bootear (sys.boot_completed=$bootCompleted): no se publica sin E2E."
    }
    $pmReady = (& $AdbPath -s $serial shell pm path android 2>$null | Out-String).Trim()
    if (-not $pmReady) { throw "El package manager de $serial no responde: no se publica sin E2E." }
}

$e2eApp = "e2e/build/outputs/apk/debug/e2e-debug.apk"
$e2eTest = "e2e/build/outputs/apk/androidTest/debug/e2e-debug-androidTest.apk"
foreach ($p in @($e2eApp, $e2eTest)) { if (-not (Test-Path $p)) { throw "Falta $p`: no se publica sin suite E2E Kotlin." } }

# Reparto por costo entre hasta 3 emuladores; si hay uno solo corre todo.
$shards = @(
    @("com.gymapp.e2e.Issue2629Test", "com.gymapp.e2e.Issue27Test", "com.gymapp.e2e.Issue285bTest", "com.gymapp.e2e.Issue3032Test"),
    @("com.gymapp.e2e.Issue31Test", "com.gymapp.e2e.Issue33Test", "com.gymapp.e2e.Issue34Test", "com.gymapp.e2e.Issue35CardTest"),
    @("com.gymapp.e2e.Issue35WarmupTest", "com.gymapp.e2e.IssueHome19Test", "com.gymapp.e2e.IssueRestAlarmTest")
)
$e2eCount = 11

function Start-E2EKotlin {
    param([string]$Serial, [string]$Tag, [string[]]$Classes)
    $outLog = Join-Path $env:TEMP "gym_gate_kotlin_$Tag.log"
    & $AdbPath -s $Serial install -r -t $e2eApp | Out-Null
    & $AdbPath -s $Serial install -r -t $e2eTest | Out-Null
    & $AdbPath -s $Serial install -r -t $apk | Out-Null
    $proc = Start-Process -FilePath $AdbPath -ArgumentList @("-s", $Serial, "shell", "am", "instrument", "-w", "-e", "class", ($Classes -join ","), "com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner") -RedirectStandardOutput $outLog -PassThru -NoNewWindow
    [pscustomobject]@{ Proc = $proc; Out = $outLog; Serial = $Serial; Tag = $Tag; Count = $Classes.Count }
}

$runs = @()
if ($deviceSerials.Count -ge 2) {
    for ($k = 0; $k -lt [Math]::Min(3, $deviceSerials.Count); $k++) {
        $runs += Start-E2EKotlin -Serial $deviceSerials[$k] -Tag "d$k" -Classes $shards[$k]
    }
} else {
    $runs += Start-E2EKotlin -Serial $deviceSerials[0] -Tag "d0" -Classes @($shards[0] + $shards[1] + $shards[2])
}
foreach ($run in $runs) { $run.Proc.WaitForExit() }

$failed = $false
$total = 0
foreach ($run in $runs) {
    $text = Get-Content $run.Out -Raw -ErrorAction SilentlyContinue
    $ok = $text -match "OK \($($run.Count) tests\)"
    Write-Host "[GATE] $($run.Serial): $($run.Count) casos -> " + $(if ($ok) { "OK" } else { "ROJO" })
    if ($ok) { $total += $run.Count } else {
        $failed = $true
        Get-Content $run.Out -ErrorAction SilentlyContinue | Select-Object -Last 40 | ForEach-Object { Write-Host $_ }
    }
}
if ($failed) { throw "E2E Kotlin rojo: no se publica." }
if ($total -ne $e2eCount) { throw "E2E Kotlin corrio $total de $e2eCount casos: no se publica." }

Write-Host "[GATE] OK unit + build + E2E"