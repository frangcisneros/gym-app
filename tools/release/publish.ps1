param([string]$Notes = "")
$ErrorActionPreference = "Stop"
Set-Location (Resolve-Path "$PSScriptRoot\..\..")

$version = (Get-Content version.txt -Raw).Trim()
$tag = "v$version"
if (git tag --list $tag) { throw "El tag $tag ya existe: subí version.txt antes de publicar." }
if (git status --porcelain) { throw "Hay cambios sin commitear: la release tiene que salir de un commit limpio." }

# El E2E es obligatorio para publicar: chequeo temprano del device para no descubrirlo
# despues del build. No existe camino silencioso sin E2E.
$devices = & adb devices 2>&1
$online = @($devices | Where-Object { "$_" -match '^\S+\s+device$' })
if ($LASTEXITCODE -ne 0 -or $online.Count -eq 0) {
    throw "Sin emulador/dispositivo ADB: publish exige la suite E2E completa. Arrancá un emulador (docs/EMULADOR.md) y reintenta. No hay -SkipE2E."
}

# Sin gate verde (unitarios + build debug + suite E2E completa) no hay release.
& "$PSScriptRoot\gate.ps1" -Stage full
if ($LASTEXITCODE -ne 0 -or -not $?) { throw "El gate de publicacion no paso: no se publica." }

# El gate ya corrió los unitarios; acá sólo falta el APK de release.
.\gradlew.bat --offline -q :app:assembleProdRelease
if ($LASTEXITCODE -ne 0) { throw "Falló el build de release: no se publica." }

$apk = "app\build\outputs\apk\prod\release\app-prod-release.apk"
if (-not (Test-Path $apk)) { throw "No se generó $apk" }
# El nombre del APK es fijo para que releases/latest/download/GymApp.apk siempre baje la última versión.
# Va un solo APK por release para que Obtainium no te pida elegir variante y pierda el update silencioso.
$asset = "GymApp.apk"
Copy-Item $apk $asset

git tag $tag
if ($LASTEXITCODE -ne 0) { throw "No se pudo crear el tag ${tag}: no se publica." }
git push origin HEAD
if ($LASTEXITCODE -ne 0) { throw "No se pudo pushear HEAD: la release quedo incompleta en el remoto." }
git push origin $tag
if ($LASTEXITCODE -ne 0) { throw "No se pudo pushear el tag ${tag}: la release quedo incompleta en el remoto." }
if ($Notes) {
    gh release create $tag $asset --title "GymApp $version" --notes $Notes
} else {
    gh release create $tag $asset --title "GymApp $version" --generate-notes
}
if ($LASTEXITCODE -ne 0) { throw "Fallo gh release create: el tag $tag quedo sin release." }
Remove-Item $asset
Write-Host "Publicado $tag con $asset"