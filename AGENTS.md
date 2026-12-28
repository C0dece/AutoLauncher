# AGENTS.md — AutoLauncher

## Проект
Кастомный Android-лаунчер `com.autolauncher` (Kotlin, Jetpack Compose, Material 3, Gradle Kotlin DSL) для головной магнитолы Teyes CC3 (Nissan Tiida C11, 2011, RHD, HR15DE 1.5L).

## Архитектура и модули
- `:app` — `AutoLauncherApplication`, `MainActivity`, `BootAndWakeReceiver`, `AutoLauncherDockHook` (Xposed/Vector `system_server`), flavors `full` / `lite`, `FileProvider`.
- `:core` — `AutoLauncherTheme` (`Graphite`/`Dark`/`Light`), `LauncherSettings`, `SettingsRepository` (DataStore), `AppLog` (ring buffer + redaction), `SystemUtils`.
- `:telemetry` — `TelemetryProvider`, `Elm327Parser`, `full` (`UsbElm327Provider`, `BtElm327Provider`, `device_filter.xml`), `lite` (`NoOpProvider`).
- `:media` — `MediaListenerService`, `MediaControllerHub`, `MediaWidgetCard`.
- `:map-host` — `MapHostController`, `MapHostCard`.
- `:shade` — `ShadeOverlayService`, `ShadeController`, `ShadeOverlayPanel`.
- `:updater` — `GitHubUpdater` (GitHub Releases + SHA-256 + `FileProvider`).
- `:diagnostics` — `DiagnosticsCollector`, `GistLogUploader`, `PermissionWizardPanel`, `DiagnosticsPanel`.

## Инварианты
- Единый `applicationId = "com.autolauncher"` и один keystore для сохранения ADB-разрешений при обновлении.
- `usb-serial-for-android` подключается строго через `fullImplementation` в `:telemetry`.
- Весь I/O и опрос OBD2 выполняются на `Dispatchers.IO`.
- В `device_filter.xml` VID/PID только в десятичном формате.
- Оверлей шторки скрывается при активном пакете камеры заднего вида.
- Токены GitHub маскируются через `AppLog.redact` и не коммитятся в репозиторий.
