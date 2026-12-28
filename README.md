# AutoLauncher (`com.autolauncher`)

Кастомный Android-лаунчер на **Kotlin + Jetpack Compose + Material 3** для головной магнитолы **Teyes CC3** в автомобиле **Nissan Tiida C11 (2011, RHD, HR15DE 1.5L)**.

- **Смартфон Huawei** используется только как Wi-Fi точка доступа и источник Bluetooth-аудио/звонков (Android Auto не требуется).
- **Навигация** (Яндекс Навигатор, 2ГИС, OsmAnd) и музыка работают нативно на самой Teyes CC3.
- **Тема по умолчанию**: `Graphite` (графитовая, не чисто чёрная), переключение `Graphite / Dark / Light`, настраиваемый акцент, фоновое свечение, радиусы/отступы/плотность, док (справа под RHD / слева / снизу / скрыт), сетка `6×4 / 8×4 / 10×5`.

## Модули

- `:app` — точка входа, flavors `full` / `lite`, `FileProvider`, единая подпись release/debug.
- `:core` — тема (`AutoLauncherTheme`), настройки (`DataStore`), модели, кольцевой буфер логов (`AppLog`), системные проверки.
- `:launcher` — главный экран, статус-бар, док, модульная сетка с изменением размеров виджетов, 3-вкладочные настройки.
- `:map-host` — `MapHostController` (Freeform-окна для навигаторов).
- `:media` — `MediaListenerService` (`NotificationListenerService` + `MediaSessionManager`) и универсальный медиа-виджет.
- `:shade` — иммерсивный режим, верхняя полоса-триггер (`SYSTEM_ALERT_WINDOW`), кастомная шторка, автоскрытие на камере ЗХ.
- `:telemetry` — `TelemetryProvider`:
  - `full`: `UsbElm327Provider` (`usb-serial-for-android`, FT232RL / CH340 / CP2102, 38400/115200 baud, `ATZ -> ATE0 -> ATSP0`, опрос 500–1000 мс) + резервный `BtElm327Provider`.
  - `lite`: `NoOpProvider` (без `usb-serial` зависимостей).
- `:updater` — проверка последнего релиза на GitHub Releases, загрузка APK, сверка `SHA-256`, установка поверх пакета.
- `:diagnostics` — мастер первого запуска, просмотр логов/`logcat`/дампов, отправка секретного **GitHub Gist** (`GistLogUploader`) для удобного чтения с ПК.

---

## Быстрый workflow для разработки и тестов (`scripts/autolauncher.ps1`)

Настроено локальное окружение: `Android SDK 34` (`D:\Android\Sdk`), `Gradle Wrapper 8.12.1`, единый ключ подписи (`signing/tiida-launcher-release.jks` + `keystore.properties`, оба в `.gitignore`).

```powershell
# Проверка окружения (JDK, SDK, Gradle, подключённые adb-устройства)
.\scripts\autolauncher.ps1 check

# Модульные тесты (OBD2 / ELM327 парсер)
.\scripts\autolauncher.ps1 test

# Сборка debug APK (full / lite)
.\scripts\autolauncher.ps1 build full
.\scripts\autolauncher.ps1 build lite

# Подписанная release-сборка + генерация .sha256
.\scripts\autolauncher.ps1 build-release full

# Установка APK на подключённую магнитолу / эмулятор
.\scripts\autolauncher.ps1 install full

# Выдача всех ADB-разрешений в один клик
.\scripts\autolauncher.ps1 grant

# Просмотр логов AutoLauncher/*
.\scripts\autolauncher.ps1 log
```

---

## Сборка и единый ключ подписи (Keystore)

Чтобы автообновления из GitHub Releases ставились **поверх** существующего приложения и **не сбрасывали выданные через ADB права**, всегда подписывайте APK одним и тем же keystore.

1. Создайте ключ (один раз):
   ```bash
   keytool -genkeypair -v -keystore signing/tiida-launcher-release.jks \
     -alias tiida_launcher -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Скопируйте `keystore.properties.example` в `keystore.properties` (оба файла ключа и `keystore.properties` находятся в `.gitignore`) и заполните пароли.
3. Соберите нужную редакцию:
   ```bash
   # Полная версия с проводной OBD2-телеметрией
   ./gradlew assembleFullRelease

   # Облегчённая версия без OBD2
   ./gradlew assembleLiteRelease
   ```
4. Сгенерируйте контрольную сумму SHA-256 для загрузки в GitHub Release рядом с APK:
   ```bash
   # Linux / macOS
   sha256sum app/build/outputs/apk/full/release/app-full-release.apk > app-full-release.apk.sha256

   # Windows PowerShell
   Get-FileHash app\build\outputs\apk\full\release\app-full-release.apk -Algorithm SHA256
   ```

---

## Установка с USB-флешки

1. Скопируйте подписанный `app-full-release.apk` (или `app-lite-release.apk`) в корень флешки (FAT32).
2. Вставьте флешку в Teyes CC3, откройте файловый менеджер, запустите APK и подтвердите установку.
3. После установки пройдите **мастер первого запуска** во вкладке **«Система и права»**.
4. Выберите `AutoLauncher` домашним экраном по умолчанию.

---

## Одноразовые ADB-команды для Bugjaeger (по Wi-Fi со смартфона Huawei)

Подключите Teyes CC3 к точке доступа Wi-Fi смартфона Huawei, включите **Отладку по Wi-Fi / ADB** в настройках разработчика магнитолы и выполните команды в **Bugjaeger → Commands (Shell)** без ноутбука:

```bash
# 1. Безопасные системные настройки (immersive.status=* и сброс в null)
adb shell pm grant com.autolauncher android.permission.WRITE_SECURE_SETTINGS

# 2. Изменение системных настроек (яркость экрана из шторки)
adb shell appops set com.autolauncher WRITE_SETTINGS allow

# 3. Оверлей поверх всех окон (полоса вызова кастомной шторки)
adb shell appops set com.autolauncher SYSTEM_ALERT_WINDOW allow

# 4. Доступ к уведомлениям для MediaListenerService (BT Huawei / Яндекс / VK / YouTube)
adb shell cmd notification allow_listener com.autolauncher/com.autolauncher.media.MediaListenerService

# 5. Статистика использования (определение камеры заднего вида)
adb shell appops set com.autolauncher GET_USAGE_STATS allow

# 6. Включение Freeform-окон для Map Host (Яндекс Навигатор / 2ГИС / OsmAnd)
adb shell settings put global enable_freeform_support 1

# 7. Права на чтение логов и системные дампы для экрана диагностики и GitHub Gist
adb shell pm grant com.autolauncher android.permission.READ_LOGS
adb shell pm grant com.autolauncher android.permission.DUMP

# 8. Исключение из оптимизации батареи и разрешение фоновой работы
adb shell dumpsys deviceidle whitelist +com.autolauncher
adb shell cmd appops set com.autolauncher RUN_IN_BACKGROUND allow
```

### Безопасный сброс `policy_control`

Если включили системный иммерсивный режим и хотите вернуть стандартный статус-бар, нажмите **«Сбросить в null»** в настройках → *Система и права* либо выполните в Bugjaeger:

```bash
adb shell settings put global policy_control null
```

---

## Отправка логов в GitHub Gist

1. Создайте на GitHub **Fine-grained Personal Access Token** с единственным правом: **Account permissions → Gists: Read and write**.
2. Вставьте токен в настройках лаунчера: **Телеметрия / О приложении → GitHub Gist токен**.
3. Нажмите **«Отправить в Gist»** — создастся **секретный** Gist с 3 файлами (`01_system_summary.txt`, `02_app_log.txt`, `03_logcat_tail.txt`). Токены автоматически маскируются функцией `AppLog.redact`.
4. Откройте полученную ссылку на ПК для чтения и доработки.
