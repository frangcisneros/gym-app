param(
    [string]$AdbPath = "adb",
    [switch]$SkipE2E
)
$ErrorActionPreference = "Stop"
Set-Location (Resolve-Path "$PSScriptRoot\..\..")

$e2eCount = 12

# 1) Unitarios + APK debug que instala el harness E2E.
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdDebug :e2e:assembleDebug :e2e:assembleDebugAndroidTest
if ($LASTEXITCODE -ne 0) { throw "Fallaron los unitarios o el build debug: el gate no pasa." }

if ($SkipE2E) {
    Write-Warning "[GATE] E2E OMITIDO POR PEDIDO MANUAL (-SkipE2E)"
    Write-Host "[GATE] OK unit + build debug (E2E omitido por -SkipE2E)"
    exit 0
}

# 2) APKs del harness: sin todos no se corre nada. Falla cerrado.
$apk = "app/build/outputs/apk/prod/debug/app-prod-debug.apk"
$e2eApp = "e2e/build/outputs/apk/debug/e2e-debug.apk"
$e2eTest = "e2e/build/outputs/apk/androidTest/debug/e2e-debug-androidTest.apk"
foreach ($p in @($apk, $e2eApp, $e2eTest)) { if (-not (Test-Path $p)) { throw "Falta $p`: no se publica sin suite E2E Kotlin." } }

# 3) Tiene que haber al menos un device ADB. Nunca se salta en silencio.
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

function Install-Apk {
    param([string]$Serial, [string]$Path)
    & $AdbPath -s $Serial install -r -t $Path | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Fallo adb install en $Serial del paquete $Path (exit $LASTEXITCODE): no se publica sin E2E."
    }
}

# Sharding nativo del runner: 12 tests (11 casos + SmokeTest) repartidos por -e numShards/-e shardIndex.
$shardCount = [Math]::Min(3, $deviceSerials.Count)

function Start-E2EKotlin {
    param([string]$Serial, [int]$ShardIndex, [int]$Shards)
    $outLog = Join-Path $env:TEMP "gym_gate_kotlin_$ShardIndex.log"
    Install-Apk -Serial $Serial -Path $e2eApp
    Install-Apk -Serial $Serial -Path $e2eTest
    Install-Apk -Serial $Serial -Path $apk
    $proc = Start-Process -FilePath $AdbPath -ArgumentList @("-s", $Serial, "shell", "am", "instrument", "-w", "-e", "numShards", "$Shards", "-e", "shardIndex", "$ShardIndex", "com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner") -RedirectStandardOutput $outLog -PassThru -NoNewWindow
    [pscustomobject]@{ Proc = $proc; Out = $outLog; Serial = $Serial; Shard = $ShardIndex }
}

$runs = @()
for ($k = 0; $k -lt $shardCount; $k++) {
    $runs += Start-E2EKotlin -Serial $deviceSerials[$k] -ShardIndex $k -Shards $shardCount
}
foreach ($run in $runs) { $run.Proc.WaitForExit() }

$failed = $false
$total = 0
foreach ($run in $runs) {
    $text = Get-Content $run.Out -Raw -ErrorAction SilentlyContinue
    $m = [regex]::Match($text, "OK \((\d+) tests?\)")
    if ($m.Success) {
        $n = [int]$m.Groups[1].Value
        $total += $n
        Write-Host "[GATE] $($run.Serial) shard $($run.Shard)/$($shardCount): $n tests OK"
    } else {
        $failed = $true
        Write-Host "[GATE] $($run.Serial) shard $($run.Shard)/$($shardCount): ROJO"
        Get-Content $run.Out -ErrorAction SilentlyContinue | Select-Object -Last 40 | ForEach-Object { Write-Host $_ }
    }
}
if ($failed) { throw "E2E Kotlin rojo: no se publica." }
if ($total -ne $e2eCount) { throw "E2E Kotlin corrio $total de $e2eCount casos: no se publica." }

Write-Host "[GATE] OK unit + build + E2E"
