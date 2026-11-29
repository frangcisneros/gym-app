param([string]$Device)
$apk = Join-Path $PSScriptRoot "..\..\app\build\outputs\apk\dev\debug\app-dev-debug.apk"
if ($Device) { adb -s $Device uninstall com.gymapp.dev 2>$null | Out-Null; adb -s $Device install $apk }
else { adb uninstall com.gymapp.dev 2>$null | Out-Null; adb install $apk }
