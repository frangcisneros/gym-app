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

# En Windows PowerShell 'python' puede resolver al alias de la Store (0 bytes, exit 0 sin
# salida). Se prefiere el python real del PATH.
$pythonExe = $null
try {
    $pythonExe = (Get-Command python.exe -All -ErrorAction SilentlyContinue | Where-Object { $_.Source -and $_.Source -notmatch 'WindowsApps' } | Select-Object -First 1).Source
} catch { $pythonExe = $null }
if (-not $pythonExe) { $pythonExe = (Get-Command python -ErrorAction SilentlyContinue).Source }
if (-not $pythonExe) { throw "No se encontro python para el E2E: no se publica." }
Write-Host "[GATE] python: $pythonExe"

# 3) E2E real. Un caso rojo corta la publicacion.
$apk = "app\build\outputs\apk\prod\debug\app-prod-debug.apk"
if (-not (Test-Path $apk)) { throw "No se genero $apk`: el gate no puede correr E2E." }
$caseFiles = @(Get-ChildItem "tools/e2e/cases/issue*.py" -File -ErrorAction SilentlyContinue)
if ($caseFiles.Count -eq 0) { throw "No hay casos E2E en tools/e2e/cases: no se publica sin casos." }

function Start-E2EShard {
    param([string]$Serial, [string]$Flow, [string[]]$Cases, [string]$Tag)
    $outLog = Join-Path $env:TEMP "gym_gate_shard_$Tag.out.log"
    $errLog = Join-Path $env:TEMP "gym_gate_shard_$Tag.err.log"
    $argList = @("tools/e2e/adb_e2e_verify.py", "--fresh", "--cases", "--flow", $Flow, "--apk", $apk, "--target", $Serial)
    foreach ($caseName in $Cases) { $argList += @("--case", $caseName) }
    $proc = Start-Process -FilePath $pythonExe -ArgumentList $argList -RedirectStandardOutput $outLog -RedirectStandardError $errLog -PassThru -NoNewWindow
    [pscustomobject]@{ Proc = $proc; Out = $outLog; Err = $errLog; Tag = $Tag }
}

if ($deviceSerials.Count -ge 3) {
    # Tres emuladores en paralelo: flow base en el primero, casos repartidos por costo.
    $shardDefs = @(
        @{ Serial = $deviceSerials[0]; Flow = "workout"; Cases = @("issue_26_29", "issue_27", "issue_28_5b"); Tag = "a" },
        @{ Serial = $deviceSerials[1]; Flow = "none"; Cases = @("issue_30_32", "issue_31", "issue_33", "issue_35_card"); Tag = "b" },
        @{ Serial = $deviceSerials[2]; Flow = "none"; Cases = @("issue_34", "issue_35_warmup", "issue_home_19", "issue_rest_alarm"); Tag = "c" }
    )
    Write-Host "[GATE] E2E en 3 shards: $($deviceSerials[0..2] -join ', ')"
    $runs = @($shardDefs | ForEach-Object { Start-E2EShard -Serial $_.Serial -Flow $_.Flow -Cases $_.Cases -Tag $_.Tag })
    foreach ($run in $runs) { $run.Proc.WaitForExit(); $run.Proc.Refresh() }
    $failed = $false
    $totalPass = 0
    $transcript = @()
    foreach ($run in $runs) {
        $lines = @(Get-Content $run.Out -ErrorAction SilentlyContinue)
        $errs = @(Get-Content $run.Err -ErrorAction SilentlyContinue)
        $transcript += $lines
        $transcript += $errs
        foreach ($line in $lines) { if ($line -match '^\[(PASS|CASE|SHARD|E2E)') { Write-Host $line } }
        foreach ($line in $errs) { if ($line -match 'FAIL|Traceback|Error') { Write-Host $line } }
        $totalPass += @($lines | Select-String -Pattern '^\[PASS\] Case ').Count
        if ($run.Proc.ExitCode -ne 0) {
            $failed = $true
            Write-Host "[GATE] shard $($run.Tag) exit $($run.Proc.ExitCode)"
        }
    }
    if ($failed) {
        $transcript | ForEach-Object { Write-Host $_ }
        throw "E2E rojo en algun shard: no se publica."
    }
    if ($totalPass -ne $caseFiles.Count) {
        $transcript | ForEach-Object { Write-Host $_ }
        throw "E2E reporto $totalPass de $($caseFiles.Count) casos entre los shards: no se publica."
    }
} else {
    # Camino secuencial: python inline + $LASTEXITCODE (el Start-Process no propaga bien el exit).
    $e2eOut = & $pythonExe tools/e2e/adb_e2e_verify.py --fresh --cases --flow workout --apk $apk --target $deviceSerials[0] 2>&1 | Tee-Object -Variable e2eTranscript
    if ($LASTEXITCODE -ne 0) {
        $e2eTranscript | ForEach-Object { Write-Host $_ }
        throw "E2E rojo: no se publica."
    }
    $passCount = @($e2eTranscript | Select-String -Pattern '^\[PASS\] Case ').Count
    if ($passCount -ne $caseFiles.Count) {
        $e2eTranscript | ForEach-Object { Write-Host $_ }
        throw "E2E reporto $passCount de $($caseFiles.Count) casos: no se publica."
    }
    $e2eTranscript | Where-Object { $_ -match '^\[(PASS|CASE|SHARD|E2E)' } | ForEach-Object { Write-Host $_ }
}

Write-Host "[GATE] OK unit + build + E2E"