"""
Собирает и устанавливает в эмулятор лёгкие APK-заглушки системных приложений Teyes CC3
(CC3 RU-2025.11.20, build 42109) без изменения основного Gradle-проекта.

Использование:
    python scripts/install_teyes_mocks.py
    python scripts/install_teyes_mocks.py --uninstall
"""

from __future__ import annotations

import pathlib
import shutil
import subprocess
import sys
import tempfile
import zipfile

ANDROID_HOME = pathlib.Path(r"D:\Dev\SDKs\Android")
BUILD_TOOLS = ANDROID_HOME / "build-tools" / "34.0.0"
ANDROID_JAR = ANDROID_HOME / "platforms" / "android-34" / "android.jar"
ADB = ANDROID_HOME / "platform-tools" / "adb.exe"
AAPT2 = BUILD_TOOLS / "aapt2.exe"
D8 = BUILD_TOOLS / "d8.bat"
APKSIGNER = BUILD_TOOLS / "apksigner.bat"
JAVAC = "javac"
KEYTOOL = "keytool"

# (package, activity, label, is_home)
MOCK_APPS = [
    ("com.android.launcher8", "com.android.launcher8.Launcher", "Teyes Launcher8 (MOCK)", True),
    ("com.syu.settings", "com.syu.settings.MainActivity", "Настройки Teyes (MOCK)", False),
    ("com.syu.canbus", "com.syu.canbus.ActivityLauncher", "CAN / Авто (MOCK)", False),
    ("com.syu.radio", "com.syu.radio.Launch", "FM-Радио (MOCK)", False),
    ("com.syu.bt", "com.syu.bt.BtAct", "Bluetooth (MOCK)", False),
    ("com.syu.eq", "com.syu.eq.activity.MainActivity", "Эквалайзер DSP (MOCK)", False),
    ("com.syu.carlink", "com.syu.carlink.MainActivity", "CarLink 2.0 (MOCK)", False),
    ("com.syu.rearcamera", "com.syu.fourcamera.act.ActFourCamera", "Камера заднего вида (MOCK)", False),
    ("com.teyes.carkit", "com.teyes.carkit.activity.MainActivity", "DVR CarKit (MOCK)", False),
    ("com.tpms3", "com.tl.tpms.activity.MainActivity", "TPMS (MOCK)", False),
]


def run(cmd: list[str], cwd: pathlib.Path | None = None) -> None:
    res = subprocess.run(cmd, cwd=str(cwd) if cwd else None, capture_output=True, text=True)
    if res.returncode != 0:
        raise RuntimeError(f"Command failed ({res.returncode}): {' '.join(cmd)}\n{res.stdout}\n{res.stderr}")


def ensure_debug_keystore(work_dir: pathlib.Path) -> pathlib.Path:
    default_ks = pathlib.Path.home() / ".android" / "debug.keystore"
    if default_ks.exists():
        return default_ks
    ks = work_dir / "debug.keystore"
    run([
        KEYTOOL, "-genkeypair", "-v",
        "-keystore", str(ks),
        "-alias", "androiddebugkey",
        "-storepass", "android",
        "-keypass", "android",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
        "-dname", "CN=Android Debug,O=Android,C=US",
    ])
    return ks


def build_mock_apk(
    pkg: str,
    activity: str,
    label: str,
    is_home: bool,
    work_root: pathlib.Path,
    keystore: pathlib.Path,
) -> pathlib.Path:
    app_dir = work_root / pkg
    src_dir = app_dir / "src"
    cls_dir = app_dir / "classes"
    dex_dir = app_dir / "dex"
    app_dir.mkdir(parents=True, exist_ok=True)
    cls_dir.mkdir(parents=True, exist_ok=True)
    dex_dir.mkdir(parents=True, exist_ok=True)

    act_pkg, act_simple = activity.rsplit(".", 1)
    java_dir = src_dir / pathlib.Path(*act_pkg.split("."))
    java_dir.mkdir(parents=True, exist_ok=True)

    home_cat = '\n                <category android:name="android.intent.category.HOME" />\n                <category android:name="android.intent.category.DEFAULT" />' if is_home else ""
    manifest = f"""<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="{pkg}"
    android:versionCode="1"
    android:versionName="1.0-mock">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="29" />
    <application
        android:label="{label}"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity
            android:name="{activity}"
            android:exported="true"
            android:screenOrientation="landscape">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />{home_cat}
            </intent-filter>
        </activity>
    </application>
</manifest>
"""
    manifest_path = app_dir / "AndroidManifest.xml"
    manifest_path.write_text(manifest, encoding="utf-8")

    # Java Activity — тёмный экран с названием, packageName и кнопкой «Закрыть».
    safe_label = label.replace("\\", "\\\\").replace('"', '\\"')
    java_code = f"""package {act_pkg};

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class {act_simple} extends Activity {{
    @Override
    protected void onCreate(Bundle savedInstanceState) {{
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#11151C"));
        root.setPadding(48, 48, 48, 48);

        TextView title = new TextView(this);
        title.setText("{safe_label}");
        title.setTextColor(Color.WHITE);
        title.setTextSize(28f);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("{pkg}\\n{activity}");
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(15f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 16, 0, 32);
        root.addView(sub);

        Button close = new Button(this);
        close.setText("Закрыть");
        close.setOnClickListener(new View.OnClickListener() {{
            @Override
            public void onClick(View v) {{
                finish();
            }}
        }});
        root.addView(close);

        setContentView(root);
    }}
}}
"""
    java_file = java_dir / f"{act_simple}.java"
    java_file.write_text(java_code, encoding="utf-8")

    # 1. javac
    run([
        JAVAC, "-source", "1.8", "-target", "1.8",
        "-encoding", "UTF-8",
        "-cp", str(ANDROID_JAR),
        "-d", str(cls_dir),
        str(java_file),
    ])

    # 2. d8 -> classes.dex
    class_files = [str(p) for p in cls_dir.rglob("*.class")]
    run([
        str(D8),
        "--min-api", "26",
        "--lib", str(ANDROID_JAR),
        "--output", str(dex_dir),
        *class_files,
    ])

    # 3. aapt2 link -> base.apk
    unsigned_apk = app_dir / "unsigned.apk"
    run([
        str(AAPT2), "link",
        "-I", str(ANDROID_JAR),
        "--manifest", str(manifest_path),
        "-o", str(unsigned_apk),
    ])

    # 4. Добавить classes.dex внутрь unsigned.apk
    with zipfile.ZipFile(unsigned_apk, "a", compression=zipfile.ZIP_DEFLATED) as zf:
        zf.write(dex_dir / "classes.dex", "classes.dex")

    # 5. apksigner
    signed_apk = app_dir / f"{pkg}.apk"
    run([
        str(APKSIGNER), "sign",
        "--ks", str(keystore),
        "--ks-pass", "pass:android",
        "--ks-key-alias", "androiddebugkey",
        "--key-pass", "pass:android",
        "--out", str(signed_apk),
        str(unsigned_apk),
    ])
    return signed_apk


def main() -> int:
    serial = "emulator-5554"
    if "--uninstall" in sys.argv:
        for pkg, _, _, _ in MOCK_APPS:
            subprocess.run([str(ADB), "-s", serial, "uninstall", pkg], check=False)
            print(f"UNINSTALLED {pkg}")
        return 0

    with tempfile.TemporaryDirectory(prefix="teyes_mocks_") as td:
        work = pathlib.Path(td)
        keystore = ensure_debug_keystore(work)
        for pkg, act, label, is_home in MOCK_APPS:
            apk = build_mock_apk(pkg, act, label, is_home, work, keystore)
            res = subprocess.run([str(ADB), "-s", serial, "install", "-r", str(apk)], capture_output=True, text=True)
            status = "OK" if res.returncode == 0 else f"FAIL: {res.stderr.strip() or res.stdout.strip()}"
            print(f"{pkg} ({act}) -> {status}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
