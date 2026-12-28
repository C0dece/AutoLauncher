param(
    [Parameter(Position = 0)]
    [ValidateSet("check", "build", "build-release", "test", "install", "grant", "log", "keygen", "reset-policy", "emu-create", "emu-start")]
    [string]$Action = "check",

    [Parameter(Position = 1)]
    [ValidateSet("full", "lite")]
    [string]$Flavor = "full"
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot

if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = "D:\Dev\SDKs\Android"
}
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$Adb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
$Gradlew = Join-Path $ProjectRoot "gradlew.bat"

function Ensure-Gradlew {
    if (-not (Test-Path $Gradlew)) {
        throw "gradlew.bat not found in $ProjectRoot"
    }
}

switch ($Action) {
    "check" {
        Write-Host "=== AutoLauncher Env Check ===" -ForegroundColor Cyan
        Write-Host "JAVA_HOME    : $env:JAVA_HOME"
        Write-Host "ANDROID_HOME : $env:ANDROID_HOME"
        Write-Host "gradlew.bat  : $(Test-Path $Gradlew)"
        Write-Host "adb.exe      : $(Test-Path $Adb)"
        Write-Host "android.exe  : $(Test-Path "$env:USERPROFILE\AppData\AndroidCLI\android.exe")"
        if (Test-Path $Adb) {
            Write-Host "`n--- Connected devices ---" -ForegroundColor Cyan
            & $Adb devices
        }
    }

    "test" {
        Ensure-Gradlew
        & $Gradlew testFullDebugUnitTest testLiteDebugUnitTest
    }

    "build" {
        Ensure-Gradlew
        if ($Flavor -eq "full") {
            & $Gradlew assembleFullDebug
        } else {
            & $Gradlew assembleLiteDebug
        }
    }

    "build-release" {
        Ensure-Gradlew
        $Task = if ($Flavor -eq "full") { "assembleFullRelease" } else { "assembleLiteRelease" }
        & $Gradlew $Task
        $ApkPath = Join-Path $ProjectRoot "app\build\outputs\apk\$Flavor\release\app-$Flavor-release.apk"
        if (Test-Path $ApkPath) {
            $Hash = (Get-FileHash $ApkPath -Algorithm SHA256).Hash.ToLower()
            $ShaFile = "$ApkPath.sha256"
            "$Hash  app-$Flavor-release.apk" | Set-Content -Path $ShaFile -Encoding ASCII
            Write-Host "APK    : $ApkPath" -ForegroundColor Green
            Write-Host "SHA256 : $Hash" -ForegroundColor Green
        }
    }

    "install" {
        if (-not (Test-Path $Adb)) { throw "adb.exe not found at $Adb" }
        $DebugApk = Join-Path $ProjectRoot "app\build\outputs\apk\$Flavor\debug\app-$Flavor-debug.apk"
        $ReleaseApk = Join-Path $ProjectRoot "app\build\outputs\apk\$Flavor\release\app-$Flavor-release.apk"
        $Apk = if (Test-Path $DebugApk) { $DebugApk } elseif (Test-Path $ReleaseApk) { $ReleaseApk } else { throw "No APK found for flavor '$Flavor'. Run build first." }
        Write-Host "Installing $Apk ..." -ForegroundColor Cyan
        & $Adb install -r $Apk
    }

    "grant" {
        if (-not (Test-Path $Adb)) { throw "adb.exe not found at $Adb" }
        $pkg = "com.autolauncher"
        Write-Host "Granting ADB permissions to $pkg ..." -ForegroundColor Cyan
        & $Adb shell pm grant $pkg android.permission.WRITE_SECURE_SETTINGS
        & $Adb shell appops set $pkg WRITE_SETTINGS allow
        & $Adb shell appops set $pkg SYSTEM_ALERT_WINDOW allow
        & $Adb shell cmd notification allow_listener "$pkg/com.autolauncher.media.MediaListenerService"
        & $Adb shell appops set $pkg GET_USAGE_STATS allow
        & $Adb shell settings put global enable_freeform_support 1
        & $Adb shell settings put global force_resizable_activities 1
        & $Adb shell settings put global policy_control "immersive.full=*"
        & $Adb shell pm grant $pkg android.permission.READ_LOGS
        & $Adb shell pm grant $pkg android.permission.DUMP
        & $Adb shell dumpsys deviceidle whitelist "+$pkg"
        & $Adb shell cmd appops set $pkg RUN_IN_BACKGROUND allow
        Write-Host "Done." -ForegroundColor Green
    }

    "reset-policy" {
        if (-not (Test-Path $Adb)) { throw "adb.exe not found at $Adb" }
        & $Adb shell settings put global policy_control null
        Write-Host "policy_control reset to null." -ForegroundColor Green
    }

    "log" {
        if (-not (Test-Path $Adb)) { throw "adb.exe not found at $Adb" }
        & $Adb logcat -s "AutoLauncher/App" "AutoLauncher/UsbELM327" "AutoLauncher/BtELM327" "AutoLauncher/MediaListener" "AutoLauncher/MapHost" "AutoLauncher/ShadeOverlay" "AutoLauncher/Updater" "AutoLauncher/GistUploader" "AndroidRuntime:E"
    }

    "emu-create" {
        $AvdDir = Join-Path $env:USERPROFILE ".android\avd"
        $Name = "Teyes_CC3_1280x720"
        $AvdPath = Join-Path $AvdDir "$Name.avd"
        $IniPath = Join-Path $AvdDir "$Name.ini"
        New-Item -ItemType Directory -Force -Path $AvdPath | Out-Null
        @(
            "avd.ini.encoding=UTF-8"
            "path=$AvdPath"
            "path.rel=avd\$Name.avd"
            "target=android-34"
        ) | Set-Content -Path $IniPath -Encoding ASCII
        @(
            "AvdId=$Name"
            "abi.type=x86_64"
            "hw.cpu.arch=x86_64"
            "hw.cpu.ncore=4"
            "hw.ramSize=2048"
            "hw.lcd.width=1280"
            "hw.lcd.height=720"
            "hw.lcd.density=160"
            "hw.lcd.depth=32"
            "hw.initialOrientation=landscape"
            "hw.gpu.enabled=yes"
            "hw.gpu.mode=auto"
            "hw.keyboard=yes"
            "hw.mainKeys=no"
            "hw.dPad=no"
            "hw.sdCard=yes"
            "disk.dataPartition.size=2048M"
            "showDeviceFrame=no"
            "image.sysdir.1=system-images\android-34\google_apis\x86_64\"
            "tag.id=google_apis"
            "tag.display=Google APIs"
        ) | Set-Content -Path (Join-Path $AvdPath "config.ini") -Encoding ASCII
        Write-Host "Created AVD '$Name' (1280x720 landscape, 160 dpi, 2GB RAM)." -ForegroundColor Green
    }

    "emu-start" {
        $Emu = Join-Path $env:ANDROID_HOME "emulator\emulator.exe"
        if (-not (Test-Path $Emu)) { throw "emulator.exe not found at $Emu" }
        Start-Process -FilePath $Emu -ArgumentList "-avd", "Teyes_CC3_1280x720", "-no-boot-anim", "-netdelay", "none", "-netspeed", "full"
        Write-Host "Starting emulator Teyes_CC3_1280x720..." -ForegroundColor Cyan
    }

    "keygen" {
        $SigningDir = Join-Path $ProjectRoot "signing"
        $KeyPath = Join-Path $SigningDir "autolauncher-launcher-release.jks"
        $PropsPath = Join-Path $ProjectRoot "keystore.properties"
        if (Test-Path $KeyPath) {
            Write-Host "Keystore already exists: $KeyPath" -ForegroundColor Yellow
            return
        }
        New-Item -ItemType Directory -Force -Path $SigningDir | Out-Null
        $Password = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 24 | ForEach-Object { [char]$_ })
        & keytool -genkeypair -v -keystore $KeyPath -alias autolauncher_launcher -keyalg RSA -keysize 2048 -validity 10000 `
            -storepass $Password -keypass $Password `
            -dname "CN=AutoLauncher, OU=Auto, O=Local, L=Vladivostok, ST=Primorye, C=RU"
        @(
            "storeFile=signing/autolauncher-launcher-release.jks"
            "storePassword=$Password"
            "keyAlias=autolauncher_launcher"
            "keyPassword=$Password"
        ) | Set-Content -Path $PropsPath -Encoding UTF8
        Write-Host "Created $KeyPath and $PropsPath (both are gitignored)." -ForegroundColor Green
    }
}
