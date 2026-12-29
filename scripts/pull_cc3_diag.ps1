param(
    [string]$Device = ""
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$SdkDir = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "D:\Dev\SDKs\Android" }
$Adb = Join-Path $SdkDir "platform-tools\adb.exe"

if (-not (Test-Path $Adb)) {
    throw "adb.exe not found at $Adb"
}

$adbArgs = @()
if ($Device) {
    if ($Device -match ":") {
        Write-Host "Connecting to $Device ..." -ForegroundColor Cyan
        & $Adb connect $Device
    }
    $adbArgs = @("-s", $Device)
}

$ts = Get-Date -Format "yyyy-MM-dd_HH-mm-ss"
$outDir = Join-Path $ProjectRoot "diag\cc3_$ts"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function Save-Adb($fileName, $shellCmd) {
    $target = Join-Path $outDir $fileName
    try {
        & $Adb @adbArgs shell $shellCmd | Out-File -FilePath $target -Encoding UTF8
        Write-Host "  [OK] $fileName" -ForegroundColor Green
    } catch {
        Write-Host "  [WARN] $fileName : $($_.Exception.Message)" -ForegroundColor Yellow
    }
}

Write-Host "=== Collecting AutoLauncher diagnostics from CC3 ===" -ForegroundColor Cyan
Write-Host "Output: $outDir"

Save-Adb "01_device_props.txt" "getprop | grep -iE 'ro\.product\.|ro\.build\.|ro\.fyt\.|ro\.syu\.|persist\.sys\.fyt'"
Save-Adb "02_autolauncher_pkg.txt" "dumpsys package com.autolauncher | head -n 120"
Save-Adb "03_window_displays.txt" "dumpsys window displays | grep -E 'mOverscan|mDisplayInfoOverscan|mNavigationBarPosition|mStable=|mDock=|mContent=|mCurrentFocus|init='"
Save-Adb "04_services.txt" "dumpsys activity services com.autolauncher"
Save-Adb "05_meminfo.txt" "dumpsys meminfo com.autolauncher"
Save-Adb "06_magisk_vector.txt" "su -c 'ls -la /data/adb/modules/ 2>&1; echo ---MODULES---; /data/adb/modules/zygisk_vector/cli modules ls 2>&1; echo ---VECTOR_LOG---; /data/adb/modules/zygisk_vector/cli log cat 2>&1 | tail -n 120'"
Save-Adb "07_overlays_and_teyes.txt" "cmd overlay list android; echo ---PACKAGES---; pm list packages | grep -E 'com\.syu\.|com\.teyes\.|com\.android\.launcher|com\.tpms|com\.autolauncher' | sort"
Save-Adb "08_logcat.txt" "logcat -d -t 800 -v time"

# Выгрузим последние сохранённые отчёты из приложения, если есть
$remoteDownloads = "/sdcard/Android/data/com.autolauncher/files/Download"
try {
    $files = (& $Adb @adbArgs shell "ls -1 $remoteDownloads 2>/dev/null" | Out-String).Trim()
    if ($files) {
        $appReportsDir = Join-Path $outDir "app_reports"
        New-Item -ItemType Directory -Force -Path $appReportsDir | Out-Null
        & $Adb @adbArgs pull $remoteDownloads $appReportsDir | Out-Null
        Write-Host "  [OK] app_reports pulled" -ForegroundColor Green
    }
} catch {
    Write-Host "  [INFO] No saved app reports" -ForegroundColor DarkGray
}

Write-Host "`nDone! Diagnostics saved to: $outDir" -ForegroundColor Green
