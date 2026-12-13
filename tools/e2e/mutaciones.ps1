# Pruebas de mutacion de la suite E2E Kotlin: reintroduce cada bug conocido, corre el caso
# que lo cubre y exige ROJO por el motivo esperado. Restaura el codigo con git checkout.
#
# Uso:  .\tools\e2e\mutaciones.ps1            (las 13)
#       .\tools\e2e\mutaciones.ps1 -Only 2,3  (solo esas)
#       .\tools\e2e\mutaciones.ps1 -DryRun   (solo valida que cada bloque exista una vez)
#
# Requiere: emulador/dispositivo unico conectado, APKs de e2e ya instaladas.
#
# Los guards de las mutaciones tienen que ser de runtime (p. ej. `System.currentTimeMillis() < 0L`):
# `Build.VERSION.SDK_INT < 0` se pliega en compilacion (constante de android.jar) y la mutacion
# queda en verde sin haber cambiado el comportamiento.
param([int[]]$Only = @(), [switch]$DryRun)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Set-Location $repo

$apk = 'app\build\outputs\apk\prod\debug\app-prod-debug.apk'
$e2eApp = 'e2e\build\outputs\apk\debug\e2e-debug.apk'
$e2eTest = 'e2e\build\outputs\apk\androidTest\debug\e2e-debug-androidTest.apk'
$runner = 'com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner'

function Resolve-Block([string]$relPath, [string]$block) {
    # El repo usa CRLF y los bloques del script LF: se iguala el salto antes de comparar.
    $text = [IO.File]::ReadAllText((Join-Path $repo $relPath))
    $nl = if ($text.Contains("`r`n")) { "`r`n" } else { "`n" }
    return @($text, $block.Replace("`r`n", "`n").Replace("`n", $nl))
}

function Replace-Once([string]$relPath, [string]$old, [string]$new, [string]$label) {
    $pair = Resolve-Block $relPath $old
    $text = $pair[0]; $oldN = $pair[1]
    $newN = (Resolve-Block $relPath $new)[1]
    $count = ([regex]::Matches($text, [regex]::Escape($oldN))).Count
    if ($count -ne 1) { throw "[$label] el bloque aparece $count veces en $relPath (se esperaba 1)" }
    [IO.File]::WriteAllText((Join-Path $repo $relPath), $text.Replace($oldN, $newN))
}

function Test-Once([string]$relPath, [string]$old, [string]$label) {
    $pair = Resolve-Block $relPath $old
    $count = ([regex]::Matches($pair[0], [regex]::Escape($pair[1]))).Count
    if ($count -ne 1) { throw "[$label] el bloque aparece $count veces en $relPath (se esperaba 1)" }
}

function Build-And-Install([string]$label) {
    & .\gradlew.bat :app:assembleProdDebug --console=plain 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "[$label] fallo :app:assembleProdDebug" }
    & adb install -r $apk 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "[$label] fallo adb install" }
}

function Invoke-Case([string]$class) {
    $sw = [Diagnostics.Stopwatch]::StartNew()
    $out = (& adb shell am instrument -w -e class $class $runner 2>&1 | Out-String)
    $sw.Stop()
    [pscustomobject]@{
        Green   = ($out -match 'OK \(1 test\)')
        Output  = $out
        Seconds = [math]::Round($sw.Elapsed.TotalSeconds, 1)
    }
}

$mutations = @(
    @{
        Id = 1; Name = 'aire externo de la card'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
                    modifier = Modifier.fillMaxSize(),
                    editing = keyboardOpen,
'@
        New  = @'
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 40.dp),
                    editing = keyboardOpen,
'@
        Class  = 'com.gymapp.e2e.Issue35CardTest'
        Expect = 'Issue #35 gap'
    },
    @{
        Id = 2; Name = 'prefill solido del plan'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
        val displayed = currentSet?.takeIf { it.isWorkingSet() && it.weightKg > 0.0 }?.let {
'@
        New  = @'
        val displayed = currentSet?.takeIf { it.weightKg > 0.0 }?.let {
'@
        Class  = 'com.gymapp.e2e.Issue35WarmupTest'
        Expect = 'el calentamiento debe abrir con el campo de PESO vacio'
    },
    @{
        Id = 3; Name = 'descanso solo en efectivas'
        File = 'app/src/main/java/com/gymapp/ui/GymViewModel.kt'
        Old  = @'
        if (nextCompleted && !updated.isDropSet()) {
'@
        New  = @'
        if (nextCompleted && !updated.isDropSet() && updated.isWorkingSet()) {
'@
        Class  = 'com.gymapp.e2e.Issue35WarmupTest'
        Expect = 'No aparecio .*descanso'
    },
    @{
        Id = 4; Name = 'toggle de calentamientos no autoritativo'
        File = 'app/src/main/java/com/gymapp/ui/GymViewModel.kt'
        Old  = @'
        if (!enabled) {
            _warmupMode.value = false
            val workoutId = uiState.value.activeWorkout?.id
            if (workoutId != null) {
                viewModelScope.launch { dao.deletePendingWarmupSets(workoutId) }
            }
        }
'@
        New  = @'
        if (false && !enabled) {
            _warmupMode.value = false
        }
'@
        Class  = 'com.gymapp.e2e.Issue35WarmupTest'
        Expect = 'sigue siendo calentamiento|WARMUP pendientes en Room'
    },
    @{
        Id = 5; Name = 'aviso sin alarma'
        File = 'app/src/main/java/com/gymapp/ui/RestTimerNotifications.kt'
        Old  = @'
    fun schedule(context: Context, triggerAtMillis: Long, isEs: Boolean, exerciseName: String) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
'@
        New  = @'
    fun schedule(context: Context, triggerAtMillis: Long, isEs: Boolean, exerciseName: String) {
        if (System.currentTimeMillis() > 0L) return
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
'@
        Class  = 'com.gymapp.e2e.IssueRestAlarmTest'
        Expect = 'no hay alarma pendiente de RestFinishedReceiver'
    },
    @{
        Id = 6; Name = 'alarma sin notificacion'
        File = 'app/src/main/java/com/gymapp/ui/RestTimerNotifications.kt'
        Old  = @'
    override fun onReceive(context: Context, intent: Intent) {
        RestTimerNotifications.showFinished(
'@
        New  = @'
    override fun onReceive(context: Context, intent: Intent) {
        if (System.currentTimeMillis() > 0L) return
        RestTimerNotifications.showFinished(
'@
        Class  = 'com.gymapp.e2e.IssueRestAlarmTest'
        Expect = 'no aparecio la notificacion del canal rest_finished_v1'
    },
    @{
        Id = 7; Name = 'deficit de #19'
        File = 'app/src/main/java/com/gymapp/domain/AdaptiveScheduler.kt'
        Old  = @'
            if (trackingStartEpochDay > 0L && date.toEpochDay() < trackingStartEpochDay) continue
'@
        New  = @'
            if (false && trackingStartEpochDay > 0L && date.toEpochDay() < trackingStartEpochDay) continue
'@
        Class  = 'com.gymapp.e2e.IssueHome19Test'
        Expect = 'no debe ver deficit/sesiones faltantes'
    },
    @{
        Id = 8; Name = 'SpaceBetween con filas finitas'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
                            verticalArrangement = Arrangement.spacedBy(plan.gapDp.dp)
                        ) {
                            plan.slots.forEach { slot ->
                                // La key preserva el estado/foco de cada fila cuando el plan
                                // agrega o quita filas (p. ej. al abrir el teclado).
                                key(slot.key) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(slot.heightDp.dp),
'@
        New  = @'
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            plan.slots.forEach { slot ->
                                // La key preserva el estado/foco de cada fila cuando el plan
                                // agrega o quita filas (p. ej. al abrir el teclado).
                                key(slot.key) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 44.dp),
'@
        Class  = 'com.gymapp.e2e.Issue35CardTest'
        Expect = 'Issue #35 aire entre filas|Issue #35 piso tactil'
    },
    @{
        Id = 9; Name = 'stats comprimidos a ancho fijo'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
            // Stats a todo el ancho: a 1.5x entra en una linea y no empuja la card.
            Text(
                text = "${WorkoutMath.formatDuration(elapsedSeconds)} • ${sessionVol.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(sessionVol.totalVolumeKg)} kg",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = GymColors.Primary,
                maxLines = 2
            )
'@
        New  = @'
            // Stats comprimidos: 40 dp de ancho reproducen el wrap por caracter.
            Text(
                text = "${WorkoutMath.formatDuration(elapsedSeconds)} • ${sessionVol.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(sessionVol.totalVolumeKg)} kg",
                modifier = Modifier.width(40.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = GymColors.Primary
            )
'@
        Class  = 'com.gymapp.e2e.Issue35CardTest'
        Expect = 'apilado:|desbordado:'
    },
    @{
        Id = 10; Name = 'texto truncado en Ajustes'
        File = 'app/src/main/java/com/gymapp/ui/GoalsAndSettingsScreens.kt'
        Old  = @'
            Text(text = title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
'@
        New  = @'
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
'@
        Class  = 'com.gymapp.e2e.LayoutAuditTest'
        Expect = 'ellipsis:'
    },
    @{
        Id = 11; Name = 'nombre del carrusel a una linea con ellipsis'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
                        Text(
                            text = exercise?.displayName(lang) ?: "#$exerciseId",
                            color = if (isFocused) GymColors.Primary else GymColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 3,
                            overflow = TextOverflow.Clip
                        )
'@
        New  = @'
                        Text(
                            text = exercise?.displayName(lang) ?: "#$exerciseId",
                            color = if (isFocused) GymColors.Primary else GymColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
'@
        Class  = 'com.gymapp.e2e.LayoutAuditTest'
        Expect = 'El ejercicio del peor nombre no esta en el carrusel'
    },
    @{
        Id = 12; Name = 'spacer de 120 dp en el header'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Stats a todo el ancho: a 1.5x entra en una linea y no empuja la card.
'@
        New  = @'
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Spacer(Modifier.height(120.dp))
            // Stats a todo el ancho: a 1.5x entra en una linea y no empuja la card.
'@
        Class  = 'com.gymapp.e2e.Issue35CardTest'
        Expect = '\[deadspace\]'
    },
    @{
        Id = 13; Name = 'header de una sola fila'
        File = 'app/src/main/java/com/gymapp/ui/WorkoutScreen.kt'
        Old  = @'
            // Stats a todo el ancho: a 1.5x entra en una linea y no empuja la card.
            Text(
                text = "${WorkoutMath.formatDuration(elapsedSeconds)} • ${sessionVol.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(sessionVol.totalVolumeKg)} kg",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = GymColors.Primary,
                maxLines = 2
            )
            // Iconos + Descartar + Finalizar en una fila: los botones se reparten el sobrante.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
'@
        New  = @'
            // Header en una sola fila: stats, iconos y botones comparten el ancho.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${WorkoutMath.formatDuration(elapsedSeconds)} • ${sessionVol.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(sessionVol.totalVolumeKg)} kg",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = GymColors.Primary,
                    maxLines = 2
                )
'@
        Class  = 'com.gymapp.e2e.LayoutAuditTest'
        Expect = 'Finalizar toca el borde|apilado:'
    }
)

if ($DryRun) {
    foreach ($m in $mutations) {
        if ($Only.Count -gt 0 -and $Only -notcontains $m.Id) { continue }
        Test-Once $m.File $m.Old "MUT $($m.Id)"
        Write-Host ("[MUT {0}] bloque OK: {1}" -f $m.Id, $m.Name)
    }
    exit 0
}

# APKs de la suite: una sola vez; el codigo de los casos no cambia entre mutaciones.
& .\gradlew.bat :e2e:assembleDebug :e2e:assembleDebugAndroidTest --console=plain 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'fallo el build de los APKs de e2e' }
& adb install -r $e2eApp 2>&1 | Out-Null
& adb install -r -t $e2eTest 2>&1 | Out-Null

# Copia en memoria de los archivos que tocan las mutaciones: se restauran tal cual estaban
# (git checkout devolveria HEAD y borraria cambios sin commitear).
$backup = @{}
foreach ($m in $mutations) {
    if (-not $backup.ContainsKey($m.File)) {
        $backup[$m.File] = [IO.File]::ReadAllBytes((Join-Path $repo $m.File))
    }
}

$rows = @()
foreach ($m in $mutations) {
    if ($Only.Count -gt 0 -and $Only -notcontains $m.Id) { continue }
    $touched = @()
    try {
        Write-Host ("[MUT {0}] {1}" -f $m.Id, $m.Name) -ForegroundColor Cyan
        Replace-Once $m.File $m.Old $m.New "MUT $($m.Id)"
        $touched += $m.File
        Build-And-Install "MUT $($m.Id)"
        $run = Invoke-Case $m.Class
        $redExpected = (-not $run.Green) -and ($run.Output -match $m.Expect)
        $msg = if ($run.Green) { 'VERDE (la suite no detecto la mutacion)' }
               elseif (-not ($run.Output -match $m.Expect)) { 'ROJO por OTRO motivo' }
               else { 'ROJO por el motivo esperado' }
        Write-Host ("[MUT {0}] {1} en {2}s" -f $m.Id, $msg, $run.Seconds) -ForegroundColor $(if ($redExpected) { 'Green' } else { 'Red' })
        if (-not $redExpected) { Write-Host $run.Output }
        $rows += [pscustomobject]@{
            Id = $m.Id; Mutacion = $m.Name; Caso = $m.Class.Split('.')[-1]
            Resultado = $msg; Segundos = $run.Seconds
        }
    }
    finally {
        foreach ($f in $touched) { [IO.File]::WriteAllBytes((Join-Path $repo $f), $backup[$f]) }
    }
}

# Restaurar la APK de la app con el codigo limpio.
Build-And-Install 'restore'

$rows | Format-Table -AutoSize | Out-String -Width 200 | Write-Host

# Reporte persistente: sobrevive al pipeline y sirve como evidencia del gate de mutaciones.
$report = Join-Path $repo 'e2e\build\mutaciones.md'
New-Item -ItemType Directory -Force -Path (Split-Path $report) | Out-Null
$md = @('# Mutaciones de la suite E2E Kotlin', '', ('Corrida: ' + (Get-Date -Format 'yyyy-MM-dd HH:mm') + ' - dispositivo ' + (& adb get-serialno)), '', '| # | Mutacion | Caso | Resultado | Segundos |', '|---|---|---|---|---|')
foreach ($r in $rows) { $md += ('| ' + $r.Id + ' | ' + $r.Mutacion + ' | ' + $r.Caso + ' | ' + $r.Resultado + ' | ' + $r.Segundos + ' |') }
$failed = @($rows | Where-Object { $_.Resultado -ne 'ROJO por el motivo esperado' })
$md += ''
$md += ('Total: ' + ($rows.Count - $failed.Count) + '/' + $rows.Count + ' en rojo por el motivo esperado.')
Set-Content -Path $report -Value $md -Encoding UTF8
Write-Host ("[MUT] {0}/{1} en rojo por el motivo esperado" -f ($rows.Count - $failed.Count), $rows.Count)
if ($failed.Count -gt 0) { exit 1 }
