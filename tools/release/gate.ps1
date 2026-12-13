param(
    [ValidateSet("fast", "case", "full")]
    [string]$Stage = "full",
    [string[]]$Cases = @(),
    [string]$AdbPath = "adb",
    [int]$MaxCases = 3
)
$ErrorActionPreference = "Stop"
Set-Location (Resolve-Path "$PSScriptRoot\..\..")

# --- Rutas fijas -------------------------------------------------------------
$testDir  = "e2e/src/androidTest/java/com/gymapp/e2e"
$apk      = "app/build/outputs/apk/prod/debug/app-prod-debug.apk"
$e2eApp   = "e2e/build/outputs/apk/debug/e2e-debug.apk"
$e2eTest  = "e2e/build/outputs/apk/androidTest/debug/e2e-debug-androidTest.apk"
$mapPath  = Join-Path $PSScriptRoot "cases-map.json"
$runLog   = Join-Path $PSScriptRoot "gate-runs.log"
$runner   = "com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner"
$gradle   = ".\gradlew.bat"
$gradleFlags = @("--offline", "-q")

# --- Contadores derivados ----------------------------------------------------
# La cantidad esperada sale de los @Test del modulo :e2e, nunca de un numero a mano:
# un caso nuevo rompia el gate al final de una corrida de 13 minutos.
function Get-TestCatalog {
    $catalog = @{}
    Get-ChildItem -Path $testDir -Filter *Test.kt -Recurse | ForEach-Object {
        $count = @(Select-String -Path $_.FullName -Pattern '^\s*@Test\b').Count - @(Select-String -Path $_.FullName -Pattern '^\s*@Ignore\b').Count
        if ($count -gt 0) { $catalog[$_.BaseName] = $count }
    }
    if ($catalog.Count -eq 0) { throw "No se encontro ningun *Test.kt con @Test en $testDir." }
    $catalog
}

function Get-CatalogTotal {
    param([hashtable]$Catalog)
    [int](($Catalog.Values | Measure-Object -Sum).Sum)
}

function Get-ExpectedForClasses {
    param([hashtable]$Catalog, [string[]]$Classes)
    $total = 0
    foreach ($c in $Classes) { $total += [int]$Catalog[$c] }
    $total
}

# --- Mapa path -> caso -------------------------------------------------------
function Read-CasesMap {
    $map = @{}
    if (-not (Test-Path $mapPath)) { return $map }
    $json = Get-Content $mapPath -Raw | ConvertFrom-Json
    foreach ($prop in $json.PSObject.Properties) {
        if ($prop.Name.StartsWith("_")) { continue }
        $map[$prop.Name] = @($prop.Value)
    }
    $map
}

# git escribe warnings de CRLF en stderr: con $ErrorActionPreference = "Stop" (PS 5.1)
# eso se vuelve error terminante. Se captura como texto y se descartan las lineas de log.
function Invoke-GitNames {
    param([string[]]$GitArguments)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $raw = & git @GitArguments 2>&1
    $ErrorActionPreference = $prev
    @($raw | ForEach-Object { "$_" } | Where-Object { $_ -and $_ -notmatch '^(warning|error|fatal):' })
}

function Get-ChangedFiles {
    $files = @()
    $files += @(Invoke-GitNames @("diff", "--name-only", "--cached"))
    $files += @(Invoke-GitNames @("diff", "--name-only", "HEAD~1"))
    @($files | Where-Object { $_ } | ForEach-Object { $_.Trim() -replace '\\', '/' } | Where-Object { $_ } | Sort-Object -Unique)
}

function Resolve-CasesFromMap {
    param([hashtable]$Map, [hashtable]$Catalog)
    $changed = Get-ChangedFiles
    if ($changed.Count -eq 0) { return @() }
    $picked = New-Object System.Collections.Generic.List[string]
    foreach ($file in $changed) {
        foreach ($key in $Map.Keys) {
            $hit = $false
            if ($key.EndsWith("/")) { $hit = $file.StartsWith($key) }
            elseif ($key.EndsWith("*")) { $hit = $file.StartsWith($key.TrimEnd("*")) }
            else { $hit = ($file -eq $key) }
            if (-not $hit) { continue }
            foreach ($caseName in $Map[$key]) {
                if (-not $Catalog.ContainsKey($caseName)) {
                    Write-Warning "[GATE] cases-map apunta a $caseName, que no existe en $testDir."
                    continue
                }
                if (-not $picked.Contains($caseName)) {
                    $picked.Add($caseName)
                    Write-Host "[GATE] $file -> $caseName"
                }
            }
        }
    }
    if ($picked.Count -eq 0) { return @() }
    $all = $picked.ToArray()
    if ($all.Count -gt $MaxCases) {
        Write-Warning "[GATE] $($all.Count) casos mapeados, se corren los primeros $MaxCases (ajusta con -MaxCases): $($all -join ', ')"
        $all = $all[0..($MaxCases - 1)]
    }
    $all
}

function Resolve-CaseFilter {
    param([hashtable]$Catalog)
    if ($Cases.Count -gt 0) {
        $names = @()
        foreach ($pattern in $Cases) {
            foreach ($p in ($pattern -split ",")) {
                $p = $p.Trim()
                if (-not $p) { continue }
                $names += @($Catalog.Keys | Where-Object { $_ -match $p })
            }
        }
        $names = @($names | Sort-Object -Unique)
        if ($names.Count -eq 0) { throw "El filtro -Cases '$($Cases -join ',')' no matchea ningun caso de $testDir." }
        return $names
    }
    $mapped = Resolve-CasesFromMap -Map (Read-CasesMap) -Catalog $Catalog
    if ($mapped.Count -eq 0) {
        Write-Warning "[GATE] Sin caso mapeado en cases-map.json para el diff actual: se corre solo el stage fast. Agrega la ruta al mapa o pasa -Cases <regex>."
        return @()
    }
    $mapped
}

# --- Dispositivo -------------------------------------------------------------
function Get-DeviceSerials {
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
    @($deviceLines | ForEach-Object { ($_ -split '\s+')[0] })
}

function Assert-DeviceReady {
    param([string[]]$Serials)
    foreach ($serial in $Serials) {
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
}

function Install-Apk {
    param([string]$Serial, [string]$Path)
    & $AdbPath -s $Serial install -r -t $Path | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Fallo adb install en $Serial del paquete $Path (exit $LASTEXITCODE): no se publica sin E2E."
    }
}

function Install-HarnessApks {
    param([string]$Serial)
    Install-Apk -Serial $Serial -Path $apk
    Install-Apk -Serial $Serial -Path $e2eApp
    Install-Apk -Serial $Serial -Path $e2eTest
}

function Read-OkCount {
    param([string]$LogPath)
    $text = Get-Content $LogPath -Raw -ErrorAction SilentlyContinue
    $m = [regex]::Match([string]$text, "OK \((\d+) tests?\)")
    if ($m.Success) { return [int]$m.Groups[1].Value }
    return -1
}

function Assert-Artifacts {
    foreach ($p in @($apk, $e2eApp, $e2eTest)) {
        if (-not (Test-Path $p)) { throw "Falta $p`: no se publica sin suite E2E Kotlin." }
    }
}

# --- Etapas ------------------------------------------------------------------
function Invoke-Fast {
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    & $gradle @gradleFlags :app:testProdDebugUnitTest :app:assembleProdDebug :e2e:assembleDebug :e2e:assembleDebugAndroidTest
    if ($LASTEXITCODE -ne 0) { throw "Fallaron los unitarios o el build debug: el gate no pasa." }
    Assert-Artifacts
    $sw.Stop()
    Write-Host ("[GATE] fast: unit + APKs OK en {0:N0} s" -f $sw.Elapsed.TotalSeconds)
}

function Invoke-Case {
    param([string[]]$Classes)
    $serials = @(Get-DeviceSerials)
    $serial = $serials[0]
    Assert-DeviceReady -Serials @($serial)
    Install-HarnessApks -Serial $serial

    $classArg = ($Classes | ForEach-Object { "com.gymapp.e2e.$_" }) -join ","
    $caseLog = Join-Path $env:TEMP "gym_gate_case.log"
    Write-Host "[GATE] case: $($Classes -join ', ') en $serial"
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $proc = Start-Process -FilePath $AdbPath -ArgumentList @("-s", $serial, "shell", "am", "instrument", "-w", "-e", "class", $classArg, $runner) -RedirectStandardOutput $caseLog -PassThru -NoNewWindow
    $proc.WaitForExit()
    $sw.Stop()

    $got = Read-OkCount -LogPath $caseLog
    if ($got -lt 0) {
        Get-Content $caseLog -ErrorAction SilentlyContinue | Select-Object -Last 40 | ForEach-Object { Write-Host $_ }
        throw "E2E rojo en $($Classes -join ', '): no se publica."
    }
    $expected = Get-ExpectedForClasses -Catalog $script:catalog -Classes $Classes
    if ($got -ne $expected) {
        throw "E2E corrio $got de $expected tests en $($Classes -join ', '): no se publica."
    }
    Write-Host ("[GATE] case: {0} tests OK en {1:N0} s" -f $got, $sw.Elapsed.TotalSeconds)
}

function Invoke-Full {
    $serials = @(Get-DeviceSerials)
    Assert-DeviceReady -Serials $serials

    # Sharding nativo del runner: todos los casos repartidos por -e numShards/-e shardIndex.
    $shardCount = [Math]::Min(3, $serials.Count)

    $runs = @()
    for ($k = 0; $k -lt $shardCount; $k++) {
        $serial = $serials[$k]
        $outLog = Join-Path $env:TEMP "gym_gate_kotlin_$k.log"
        Install-HarnessApks -Serial $serial
        $proc = Start-Process -FilePath $AdbPath -ArgumentList @("-s", $serial, "shell", "am", "instrument", "-w", "-e", "numShards", "$shardCount", "-e", "shardIndex", "$k", $runner) -RedirectStandardOutput $outLog -PassThru -NoNewWindow
        $runs += [pscustomobject]@{ Proc = $proc; Out = $outLog; Serial = $serial; Shard = $k }
    }
    foreach ($run in $runs) { $run.Proc.WaitForExit() }

    $failed = $false
    $total = 0
    foreach ($run in $runs) {
        $n = Read-OkCount -LogPath $run.Out
        if ($n -ge 0) {
            $total += $n
            Write-Host "[GATE] $($run.Serial) shard $($run.Shard)/$($shardCount): $n tests OK"
        } else {
            $failed = $true
            Write-Host "[GATE] $($run.Serial) shard $($run.Shard)/$($shardCount): ROJO"
            Get-Content $run.Out -ErrorAction SilentlyContinue | Select-Object -Last 40 | ForEach-Object { Write-Host $_ }
        }
    }
    if ($failed) { throw "E2E Kotlin rojo: no se publica." }
    $expected = Get-CatalogTotal -Catalog $script:catalog
    if ($total -ne $expected) { throw "E2E Kotlin corrio $total de $expected casos: no se publica." }
    Write-Host "[GATE] full: $total/$expected tests OK"
}

# --- Main --------------------------------------------------------------------
$script:catalog = Get-TestCatalog
$casesDesc = "-"
$start = Get-Date
$exitCode = 0
Write-Host "[GATE] stage=$Stage tests-en-catalogo=$((Get-CatalogTotal -Catalog $script:catalog))"

$classes = @()
try {
    # Los casos se resuelven antes del build: si el build falla, igual queda en el log que se iba a correr.
    if ($Stage -eq "case") {
        $classes = @(Resolve-CaseFilter -Catalog $script:catalog)
        $casesDesc = if ($classes.Count -gt 0) { $classes -join "+" } else { "sin-caso-mapa" }
    }
    if ($Stage -eq "full") { $casesDesc = "ALL" }

    Invoke-Fast

    switch ($Stage) {
        "fast" { }
        "case" { if ($classes.Count -gt 0) { Invoke-Case -Classes $classes } }
        "full" { Invoke-Full }
    }
} catch {
    Write-Host "[GATE] ROJO: $($_.Exception.Message)"
    $exitCode = 1
} finally {
    $wall = [int]((Get-Date) - $start).TotalSeconds
    $result = if ($exitCode -eq 0) { "OK" } else { "ROJO" }
    $line = "{0} stage={1} casos={2} wall={3}s {4}" -f (Get-Date -Format "yyyy-MM-ddTHH:mm:ss"), $Stage, $casesDesc, $wall, $result
    Add-Content -Path $runLog -Value $line
    Write-Host "[GATE] $line"
}
exit $exitCode