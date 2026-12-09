param([string]$Notes = "")
$ErrorActionPreference = "Stop"
Set-Location (Resolve-Path "$PSScriptRoot\..\..")

$version = (Get-Content version.txt -Raw).Trim()
$tag = "v$version"
if (git tag --list $tag) { throw "El tag $tag ya existe: subí version.txt antes de publicar." }
if (git status --porcelain) { throw "Hay cambios sin commitear: la release tiene que salir de un commit limpio." }

# Sin tests verdes no hay release.
.\gradlew.bat :app:testProdDebugUnitTest :app:assembleProdRelease
if ($LASTEXITCODE -ne 0) { throw "Fallaron los tests o el build: no se publica." }

$apk = "app\build\outputs\apk\prod\release\app-prod-release.apk"
if (-not (Test-Path $apk)) { throw "No se generó $apk" }
# El nombre del APK es fijo para que releases/latest/download/GymApp.apk siempre baje la última versión.
# Va un solo APK por release para que Obtainium no te pida elegir variante y pierda el update silencioso.
$asset = "GymApp.apk"
Copy-Item $apk $asset

git tag $tag
git push origin HEAD
git push origin $tag
if ($Notes) {
    gh release create $tag $asset --title "GymApp $version" --notes $Notes
} else {
    gh release create $tag $asset --title "GymApp $version" --generate-notes
}
Remove-Item $asset
Write-Host "Publicado $tag con $asset"
