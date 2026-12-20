# Runs every check. Exits non-zero when any of them fails.
#
#   .\scripts\check.ps1              # all checks; uses the connected device or emulator if there is one
#   .\scripts\check.ps1 -NoDevice    # skip instrumented tests and the release launch
#
# With a device connected, the app is uninstalled first, which deletes its data on that device.
param([switch]$NoDevice)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)

function Invoke-Step([string]$Name, [scriptblock]$Command) {
    Write-Host "`n== $Name" -ForegroundColor Cyan
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "$Name failed (exit code $LASTEXITCODE)" }
}

Invoke-Step 'Rust unit tests' { cargo test --manifest-path rust/Cargo.toml }
Invoke-Step 'Build, unit tests, lint and release build' { .\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleRelease }

$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$adb = "$sdk\platform-tools\adb.exe"
$devices = @(& $adb devices | Select-String "`tdevice$")
if ($NoDevice -or $devices.Count -eq 0) {
    Write-Host "`nNo device used: instrumented tests and the release launch were skipped." -ForegroundColor Yellow
    exit 0
}
if ($devices.Count -gt 1 -and -not $env:ANDROID_SERIAL) { throw 'Several devices are connected. Set $env:ANDROID_SERIAL.' }

$results = 'app/build/outputs/androidTest-results', 'engine/build/outputs/androidTest-results'
$results | Where-Object { Test-Path $_ } | Remove-Item -Recurse -Force
# A leftover install, also of the test package after a stopped run, makes API 26 refuse the test install.
& $adb uninstall app.maritime.worldtime | Out-Null
& $adb uninstall app.maritime.worldtime.test | Out-Null
Invoke-Step 'Instrumented tests' { .\gradlew.bat connectedDebugAndroidTest }

# Gradle once exited 0 when a test process crashed before running anything, so read the results too.
foreach ($dir in $results) {
    $suites = @(Get-ChildItem $dir -Recurse -Filter *.xml | ForEach-Object { ([xml](Get-Content $_.FullName)).testsuites })
    $tests = ($suites | Measure-Object -Property tests -Sum).Sum
    $failed = ($suites | Measure-Object -Property failures -Sum).Sum + ($suites | Measure-Object -Property errors -Sum).Sum
    Write-Host "$dir : $tests tests, $failed failed"
    if ($tests -eq 0 -or $failed -gt 0) { throw "Instrumented tests in $dir did not all pass" }
}

Write-Host "`n== Release launch" -ForegroundColor Cyan
$buildTools = Get-ChildItem "$sdk\build-tools" | Sort-Object { [version]$_.Name } | Select-Object -Last 1
$signed = 'app/build/outputs/apk/release/app-release-check.apk'
& "$($buildTools.FullName)\apksigner.bat" sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-pass pass:android `
    --key-pass pass:android --ks-key-alias androiddebugkey --out $signed app/build/outputs/apk/release/app-release-unsigned.apk
if ($LASTEXITCODE -ne 0) { throw 'Signing the release APK with the debug key failed' }
& $adb uninstall app.maritime.worldtime | Out-Null
& $adb install $signed
if ($LASTEXITCODE -ne 0) { throw 'Installing the release APK failed' }
& $adb logcat -c
& $adb shell am start -W -n app.maritime.worldtime/com.maritime.app.MainActivity | Out-Null
Start-Sleep -Seconds 5
$crashes = @(& $adb logcat -d 'AndroidRuntime:E' '*:S' | Select-String 'FATAL EXCEPTION')
$engine = & $adb logcat -d 'MariTime:*' '*:S' | Select-String 'engine'
Write-Host "Engine log: $engine"
if ($crashes.Count -gt 0) { throw 'The release build crashed at launch' }
if (-not ($engine -match 'engine ready')) { throw 'The release build did not report the engine as ready' }

Write-Host "`nAll checks passed." -ForegroundColor Green
