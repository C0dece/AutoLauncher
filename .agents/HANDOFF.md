# HANDOFF — AutoLauncher
Обновлено: 2026-12-24 15:21

## Цель
Кастомный Android 10 лаунчер (`com.autolauncher`, `1280×720` landscape) для головной магнитолы **Teyes CC3** (`FYT7862` / `UMS512`, `FYT=53`, Magisk v27.0, Nissan Tiida C11 2011 RHD HR15DE FWD CVT).
**Нативный правый док `58dp`, постоянный верхний статус-бар `34dp` и обновлённая шторка с конструктором, крупным плеером и полным свайпом всех уведомлений ГОТОВЫ и проверены на `emulator-5554`.**

## Сделано
- **Возвращён полноценный конструктор экранов и виджетов (`LauncherSettings.kt`, `SettingsRepository.kt`, `LauncherScreen.kt`, `SettingsDialog.kt`, `Cc4HomePage.kt`)**:
  - В `LauncherSettings` + DataStore добавлены `customGridEnabled: Boolean = false` и `pageCount: Int = 2` (`coerceIn(1, 8)`).
  - Возвращены входы в режим редактирования: кнопка **«Редактировать экраны и виджеты»** во вкладке **«Сетка и док»** (плюс кнопка «Классический экран CC4» при активной сетке), долгое нажатие на свободной зоне `Cc4HomePage` и `WidgetGridPage`, и кнопка-карандаш в `LauncherStatusBar`.
  - При выходе кнопкой **«Готово»** страницы 0 и 1 больше не подменяются обратно на статичные `Cc4HomePage`/`Cc4TelemetryPage`, а отображают сохранённую сетку `WidgetGridPage`.
  - В нижней панели конструктора добавлены кнопки **`+ Экран`** и **`Удалить экран`** (сдвигая индексы `page`), кликабельное переключение плотности **`Сетка: ...`** и `horizontalScroll`.
  - В `WidgetGridPage`: `roundToInt()` вместо `.toInt()` для плавного drag & resize, ручка изменения размера увеличена до `36dp`.
  - Проверено на `emulator-5554`: вход через «Сетка и док», удаление «Погоды», ресайз «Часов» `2×2 → 3×2`, сохранение после «Готово».
  - Сборка: `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 43s`.
- **Док без морганий (`AlwaysOnDockService.kt` + `ShadeOverlayService.kt`)**:
  - Убрано скрытие дока при открытой шторке и при `fg == null` — док скрывается **только** при активной камере заднего вида (больше не залипает в `View.GONE` и не показывает белый системный `NavigationBar0`).
  - Раскрытая шторка ограничена по ширине `screenWidth - dockWidth` (`1222px`), открывается строго слева от дока.
- **Плеер в шторке (`ShadeOverlayPanel.kt`)**:
  - Высота блока `112dp` (слайдеры слева по `52dp`, обложка `92×92dp`).
  - Крупные круглые кнопки управления **`56 / 72 / 56dp`** (`CircleShape`, иконки `30 / 38 / 30dp`).
  - Чипы источников с `widthIn(max = 150.dp)` + `TextOverflow.Ellipsis` + `horizontalScroll` (не ломаются при любом количестве источников).
  - В строке кнопок шторки через `BoxWithConstraints` всегда помещается ровно целое число плиток (до 7 без скролла, при `> 7` скролл шагом в 7 целых плиток).
  - Раскрытая шторка переведена на `TYPE_NAVIGATION_BAR_PANEL (2024)` с непрозрачным фоном `0xFF14171D` и без `SYSTEM_UI_FLAG_HIDE_NAVIGATION`, поэтому системный `StatusBar` не просвечивает и приложения не растягиваются за док.
- **Постоянный верхний статус-бар `34dp` (`ShadeOverlayService.kt` + `magisk/autolauncher-no-statusbar`)**:
  - `AutoLauncherNoStatusBarOverlay.apk` пересобран с `status_bar_height* = 34dp`, `navigation_bar_height* = 0dp`, `navigation_bar_width = 58dp` (`mStable=[0,34][1222,720]`).
  - `PersistentStatusBar` (`1222×34px`, `TYPE_NAVIGATION_BAR_PANEL (2024)`) всегда виден поверх всех сторонних приложений и рисует элементы из `statusBarOrder` / `statusBarItems`.
  - Переключатель **«Прозрачная верхняя полоса на главном экране»** (`statusBarTransparentOnHome = true` по умолчанию) в DataStore и вкладке **«Шторка и камера»**; состояние берётся напрямую из `Lifecycle` `MainActivity` (`ON_RESUME`/`ON_PAUSE`, `_launcherForeground = false` по умолчанию).
  - Автоматически скрывается при камере заднего вида и при раскрытой шторке (`isCamera || ShadeController.isOpen.value`).
  - На главном экране (`LauncherScreen.kt`) при `ShadeController.overlayActive` дублирующий статус-бар заменяется на `Spacer(34.dp)`.
- **Смахивание ВСЕХ уведомлений (`MediaListenerService.kt` + `ShadeOverlayPanel.kt`)**:
  - `NotificationHub.dismiss` / `clearAll` сохраняют `dismissedKeys`, поэтому смахивание, крестик `×` и «Очистить все» работают даже для системных `isClearable = false` уведомлений (`AutoLauncher is displaying over other apps`, `Vector loaded`, `USB debugging connected`, `Charging`).
  - `Modifier.draggable` вынесен на внешний `Box` до `.clickable`, порог `64dp` / `velocity >= 350`.
- **Обновлённая шторка и конструктор (`ShadeOverlayPanel.kt`, `ShadeOverlayService.kt`, `SettingsDialog.kt`, `LauncherScreen.kt`, `LauncherSettings.kt`, `SettingsRepository.kt`, `MediaListenerService.kt`)**:
  - **Кнопка «Конструктор»** в шторке (и поверх всех окон через `ShadeController.openSettingsTabRequests`) открывает вкладку **«Шторка и камера»** (`initialTab = 3`).
  - В DataStore добавлены и сохраняются состав + порядок для:
    1. **Закрытой шторки / статус-бара** (`statusBarOrder`, `statusBarItems`: `RECENTS`, `BLUETOOTH`, `CELLULAR`, `WIFI`, `VOLUME`, `DATE`, `CLOCK`, `VOLTAGE`, `COOLANT`, `OBD_STATE`);
    2. **Кнопок раскрытой шторки** (`shadeTilesOrder`, `shadeTilesEnabled`: `WIFI`, `BLUETOOTH`, `HOTSPOT`, `MUTE`, `THEME`, `SCREEN_OFF`, `OBD`, `CLEAN_RAM`).
  - В `ShadeOverlayPanel.kt`:
    - Кнопки переведены в **одну строку** с горизонтальным скроллом.
    - Средний блок: слева компактные **Яркость** и **Громкость** (`weight(0.40f)`), справа увеличенный **плеер с обложкой `76dp`** (`weight(0.60f)`).
    - Уведомления: **свайп по одному** (`SwipeableNotificationCard`), крестик `×` и кнопка **«Очистить все»**.
  - В `NotificationHub` добавлен `seedDemoNotifications()` (кнопка **«Показать тестовые уведомления»** в настройках шторки) с 3 тестовыми уведомлениями с action-кнопками (`Яндекс.Навигатор`, `Telegram`, `Tiida System`).
  - Проверено скриншотами на `emulator-5554` (раскрытая шторка, «Конструктор» → «Шторка и камера», тестовые уведомления с кнопками, свайп-удаление `8 → 7`).
  - Сборка: `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 40s`.
- **Нативный правый док `58dp` через LSPosed/Vector (`AutoLauncherDockHook.kt` + `AlwaysOnDockService.kt`)**:
  - На `emulator-5554` установлены Magisk-модули `Zygisk Next 1.5.3` (`zygisksu`) и `Vector v2.2` (`zygisk_vector`, API 102, Xposed-совместимый форк LSPosed от JingMatrix).
  - В `com.autolauncher` встроен минимальный Xposed-модуль (`app/src/main/java/com/autolauncher/xposed/AutoLauncherDockHook.kt`, `assets/xposed_init`, `res/values/arrays.xml`, `meta-data` в `AndroidManifest.xml`, `compileOnly("de.robv.android.xposed:api:82")` из `https://api.xposed.info/`).
  - Scope модуля в Vector CLI: `android/0` и `system/0` (в Vector `system_server` обозначается как `system/0`!).
  - В `system_server` хукаются:
    1. `com.android.server.wm.DisplayPolicy.navigationBarCanMove()` → `true`.
    2. `com.android.server.wm.DisplayPolicy.navigationBarPosition(III)I` → `2` (`NAV_BAR_RIGHT`) при `displayWidth > displayHeight`.
    3. `com.android.server.wm.DisplayPolicy.prepareAddWindowLw(WindowState, LayoutParams)I` → `0` (`ADD_OKAY`) для `type == 2024` и `packageName == "com.autolauncher"`.
    4. `com.android.server.policy.PhoneWindowManager.checkAddPermission(LayoutParams, int[])I` → `0` (`ADD_OKAY`, `outAppOp[0] = -1`) для `type == 2024` и `packageName == "com.autolauncher"`.
  - В `AlwaysOnDockService.kt` полностью удалена вся логика `wm overscan` / калибровки `SurfaceView` / `overscanPrefs` (`+26/-107` строк); при старте выполняется одноразовый `wm overscan reset`, окно прикрепляется как `TYPE_NAVIGATION_BAR_PANEL (2024)` поверх `NavigationBar0` (`mBaseLayer=241000 > 231000`) с безопасным fallback на `TYPE_APPLICATION_OVERLAY` (`wm.removeViewImmediate(host)` перед fallback).
  - Проверено на `emulator-5554`:
    - `mOverscan=[0,0][1280,720]`, `mDisplayInfoOverscan=[0,0][0,0]`, `mNavigationBarPosition=2`
    - `mStable=[0,0][1222,720]`, `mDock=[0,0][1222,720]`, `mContent=[0,0][1222,720]`
    - `Google Maps` (`SurfaceView`: `[0, 0, 1222, 720]`), `Organic Maps` и `Settings` (`mWindowingMode=fullscreen`, `mAppBounds=Rect(0, 0 - 1222, 720)`) — идеально без белых полос, недорезерва и смещения кнопок.
    - Тап по кнопке Домой (`input tap 1251 36`) мгновенно возвращает `com.autolauncher/.MainActivity`.
  - Сборка: `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 19s`.
- **Остальное (ранее)**: 1:1 порт макета `teyes_cc4_pro_1_1_1` (`Cc4HomePage.kt`), `RecentAppsTracker.kt`, `RecentsOverlay.kt`, `ShadeOverlayPanel.kt`, `MediaListenerService.kt`, `MapHostCard.kt`, `MediaWidgetCard.kt`, RRO-модуль `magisk/AutoLauncherNoStatusBar-magisk.zip` (`navigation_bar_width = 58dp`).

## Удалённые виджеты главного экрана (`Cc4HomePage.kt`, 2026-12-24)
С главного экрана (`Cc4HomePage.kt`) убраны виджеты; на экране оставлено **FM-радио** (`FmRadioCard`) и свободная зона справа. Функционал удалённых блоков зафиксирован для возможного возврата/переноса:
1. **Часы и дата**: живое время `HH:mm` (обновление каждые `15с`), дата `EEEE, d MMMM` (ru), два бейджа — статус OBD (`OBD · OK` / `OBD · Пауза` / `OBD2`) и модель (`Tiida C11`).
2. **Скорость (спидометр OBD2)**: чтение `telemetry.speedKmh` (PID `01 0D`), крупное число + единицы `км/ч`, горизонтальная полоса прогресса `0..160 км/ч`; клик открывал вкладку телеметрии (`onOpenObdPage`).
3. **Телеметрия (плитка-ярлык)**: заголовок «Телеметрия», подзаголовок `HR15DE · OBD2`; клик открывал страницу телеметрии (`onOpenObdPage`).
4. **Камера (плитка-ярлык)**: заголовок «Камера», подзаголовок `DVR / Обзор`; клик запускал первый найденный пакет из `com.syu.dvr`, `com.syu.rearcamera`, `com.syu.camera`.
5. **Bluetooth / «Не подключено»**: live-проверка `BluetoothManager.adapter.isEnabled` (`Bluetooth / Активен` или `Не подключено / Нажмите для связи`); клик открывал `com.syu.bt` либо системный `Settings.ACTION_BLUETOOTH_SETTINGS`.
6. **OBD Live (`ObdLiveCard`)**: заголовок `OBD Live · Tiida C11 · HR15DE`, индикатор соединения, кнопка **«Пауза / Откл.» / «Возобновить»** (освобождение USB ELM327 для CVTz50, при возобновлении вызывался `onReconnectObd`). 3 верхние плитки: **ОЖ ДВС** (`01 05`, °C, бейдж `Прогрев`/`Норма` ≥75/`Высок.` ≥102, шкала `0..130°C`), **Бортсеть** (`ATRV`, В, статусы `Низкий заряд` / `АКБ в норме` ≥12.2В / `Зарядка в норме` ≥13.5В), **Расход** (`MAF+VSS`: при `speed > 5` в `л/100 км`, иначе ХХ в `л/ч`). 3 нижние плитки: **Обороты** (`01 0C`, пометка `Х.Х.` при `1..999`), **Дроссель** (`01 11`, `%`), **MAF** (`01 10`, `г/с`). Футер: статус источника (`telemetry.source: status.label` / «USB освобождён (для CVTz50)») и ссылка **«Бортовой журнал»** (`onOpenObdPage`).
7. **Текущая поездка (`CurrentTripCard`)**: локальный ежесекундный расчёт при активном `connected` из реальных `speedKmh` и `fuelRateLph` — 4 KPI (**Пробег** км, **Время** `MM:SS`, **Сожжено** л, **Средний** л/100 км при пробеге ≥0.05 км) + строка **«Прогрев до 60 °C»** по `coolantTempC` (`Ожидание OBD2` / `<60°C` / `Прогрет · N°C`). Клик открывал `onOpenObdPage`.
8. **Виджет быстрых действий (`QuickRouteBtn` на `Cc4HomePage.kt`, верх левой колонки)**: убран целиком — содержал 3 кнопки: **«Навигация»** (запуск `defaultNavPackage`), **«АЗС»** (запуск `defaultNavPackage`), **«Сплит»** (`onToggleSplit`, режим разделённого экрана).
9. **Карточка «Nissan Tiida C11 · HR15DE 1.5 (FWD)» (`Cc4TelemetryPage.kt`, низ центр)**: бейдж `Онлайн`/`Ожидание`, 3 плитки (`STFT / LTFT (01 06/07)`, `Нагрузка ДВС (01 04)` по дросселю `01 11`, `АКБ покой (12 ч)` по текущему бортсети), подсказка о недоступности тока утечки в мА через OBD2 на C11.
10. **Карточка «ELM327 ${telemetry.source}» (`Cc4TelemetryPage.kt`, низ право)**: индикатор + бейдж `OK`/`OFF`, блок «Ошибки ЭБУ (Mode 03)» (`telemetry.status.label`, `telemetry.errorMessage` / `ISO 15765-4 CAN · 500k`), кнопки **«Подкл. USB»** (`onReconnectObd`) и **«Журнал →»** (`onOpenLogbook`).
11. **Блок быстрых иконок (`QuickAppSquare` на `Cc4HomePage.kt`, низ право)**: 3 квадратные кнопки быстрого запуска — **«Навигатор»** (`defaultNavPackage` или `ru.yandex.yandexnavi`), **«Я.Музыка»** (первый доступный из `ru.yandex.music`, `com.syu.music`), **«Chrome»** (`com.android.chrome`).

*Примечание:* верхний кластер датчиков на `Cc4TelemetryPage.kt`, слайдеры Яркость/Громкость, бортовой журнал (`ObdLogbookOverlay.kt`) и весь OBD2-бэкенд (`:telemetry`) не тронуты.

- **Обновление 2026-12-28 (виджеты, единая тема, перенос между экранами, диагностика карт)**:
  - **Карты в виджете (`MapHostCard.kt`, `LauncherScreen.kt`)**: найдена корневая причина открытия Google Maps на весь экран на `emulator-5554` — в Magisk DB был только `uid=2000|policy=2` (`run-as com.autolauncher su -c id` → `Permission denied`), поэтому `VirtualDisplayBridge.isAvailable` возвращал `false`, а при `enable_freeform_support=0` `MapHostController.launchInBounds` падал в fullscreen. Убран блокирующий вызов `VirtualDisplayBridge.isAvailable` с UI-потока в `LauncherScreen.kt`; в `MapHostCard.kt` добавлена перепроверка на `ON_RESUME`, понятный fallback («Для окна нужен Root или Shizuku») с кнопками «Открыть» и «Карта», а также запрет случайного fullscreen-запуска при тапе.
  - **Каталог и дефолты (`LauncherSettings.kt`, `SettingsRepository.kt`)**: удалён `QUICK_ACTIONS` (Домой / Работа / OBD2), в т.ч. фильтруется из старых сохранённых размещений; `APP_GRID` (полка приложений) убран из `defaultPlacements()`, но оставлен в `WIDGET_CATALOG`; добавлены `WidgetType.FM_RADIO`, `WidgetType.APP_WIDGET`, `WidgetCategory.APPS`, `defaultMediaPackage` и полный каталог виджетов (основные + OBD2).
  - **Единый стиль темы и адаптивность (`MediaWidgetCard.kt`, `Cc4HomePage.kt`, `TelemetryCard.kt`, `MapHostCard.kt`, `LauncherScreen.kt`)**: все виджеты переведены на `autoLauncherGlass` и `style.*` (убран хардкод цветов). В `MediaWidgetCard` убрано пустое место сверху, добавлен адаптивный горизонтальный/вертикальный макет, в нижней панели отображаются именно **активные плееры** (`media.activeSessions`) + кнопка выбора плеера по умолчанию. `FmRadioWidget` вынесен для переиспользования в сетке. В `TelemetryCard` выровнены круглые датчики (`ОЖ`, `VSS`, `RPM`) через `weight` + `aspectRatio(matchHeightConstraintsFirst = true)` и нижние плитки (`РАСХОД`, `MAF`, `АКБ`, `ГАЗ`) по одной линии; в `ObdMetricTileCard` добавлены шкалы прогресса.
  - **Режим редактирования и пикер (`LauncherScreen.kt`, `WidgetPickerDialog.kt`, `WidgetAppsPickerOverlay.kt`)**: из нижней панели редактирования убраны «Сетка» и «Тема» (настраиваются только в настройках), добавлена навигация `← N / M →` и кнопки переноса каждого виджета на соседний экран (`←` / `→`). Окно «Виджеты и приложения» расширено (3 вкладки, крупные карточки 2-в-ряд, подвкладки **Виджеты** через `AppWidgetManager`/`AppWidgetHost` и **Ярлыки** `APP_SHORTCUT` в ячейку сетки). В `WidgetAppsPickerOverlay` добавлен выбор **«По умолчанию»** для карты и плеера.
  - Сборка: `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 27s`, проверено на `emulator-5554` (главный экран, OBD2, режим редактирования, пикер виджетов).

## В процессе / Следующий шаг
- Перенос решения на реальную **Teyes CC3** (`arm64-v8a`, FYT7862, Magisk v27.0):
  1. Включить Zygisk в Magisk v27.0 (либо поставить `Zygisk Next 1.5.3`).
  2. Установить `Vector v2.2` (`zygisk_vector`) и перезагрузить магнитолу.
  3. Установить свежий `app-full-debug.apk` (или release), включить `com.autolauncher` в Vector со scope `system/0` (`cli modules enable com.autolauncher && cli scope set com.autolauncher system/0`) и перезагрузить.

## Архитектурные решения
- Нативный `NAV_BAR_RIGHT` через `AutoLauncherDockHook` + RRO `navigation_bar_width = 58dp` + `TYPE_NAVIGATION_BAR_PANEL (2024)` вместо `wm overscan` и `freeform`.
- Единый `applicationId = "com.autolauncher"`, `namespace` модуля `:launcher` = `com.autolauncher.ui`.
- Без `Modifier.blur()` / `RenderEffect` (Android 10 / UIS7862).
- Всегда скрывать док при активной камере заднего вида (`com.syu.rearcamera`, `com.syu.camera`, `com.fyt.camera`, `com.syu.dvr`).
- Не трогать и не выгружать защищённые пакеты FYT/Teyes (`com.syu.ms`, `com.topjohnwu.magisk` и др.).

## Грабли (Caveats & Anti-Patterns)
- **Vector / LSPosed scope для `system_server`**: в CLI обязательно указывать **`system/0`** (одного `android/0` недостаточно, модуль загрузится только в собственный процесс).
- **`DisplayPolicy.prepareAddWindowLw`** на Android 10 отдельно проверяет `android.permission.STATUS_BAR_SERVICE` для типа `2024` — недостаточно хукать только `PhoneWindowManager.checkAddPermission`.
- **`wm.addView(host, params)` при ошибке** может оставить `host` зарегистрированным в `WindowManagerGlobal`: перед fallback-`addView` обязательно вызывать `runCatching { wm.removeViewImmediate(host) }`.
- **`freeform` (`--windowingMode 5`)** на Android 10 рисует серый title bar (`decor caption`) и запоминается в задаче.
- **`wm overscan`** сломан на Android 10 для `SurfaceView` (2× в Organic Maps, 3× в Google Maps) — не возвращать.
- **`UsageStatsManager.queryUsageStats(INTERVAL_DAILY)`** тормозит; использовать `queryEvents` (`MOVE_TO_FOREGROUND` / `ACTIVITY_RESUMED`).

## Ключевые файлы
- `app/src/main/java/com/autolauncher/xposed/AutoLauncherDockHook.kt` — системный Xposed-хук (`DisplayPolicy` + `PhoneWindowManager`).
- `launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt` — правый док `58dp` (`TYPE_NAVIGATION_BAR_PANEL` + fallback).
- `core/src/main/kotlin/com/autolauncher/core/util/SystemUtils.kt` — `getForegroundPackage()` (`UsageEvents`), `forceStopApp()`.
- `magisk/autolauncher-no-statusbar/` — RRO-модуль (`status_bar_height* = 0dp`, `navigation_bar_height* = 0dp`, `navigation_bar_width = 58dp`).

## Обновление 2026-12-25 (шторка, матово-белый акцент, погода, VirtualDisplay)
- **Шторка (`ShadeOverlayPanel.kt`, `ShadeOverlayService.kt`)**:
  - Два положения высоты: компактная (половина) ↔ **во весь рост** (тап/свайп по нижней ручке).
  - Компоновка: слева `71%` — 3 строки по `52.dp` (4 обязательные кнопки `Wi-Fi`/`BT`/`Ребут` 2-tap/`Экран`; 2 слайдера в ряд `Яркость`/`Громкость`; 5 модульных кнопок `Модем`/`Звук`/`Ночь`/`OBD2`/`ОЗУ` с горизонтальным скроллом и индикатором переполнения при `> 5`); справа `29% × 172.dp` — узкий квадратный плеер с обложкой `64.dp`, капсулой прогресса `12.dp` (без текста-подсказки при простое) и нетронутыми `Prev`/`Play`/`Next`.
  - В шапке шторки рядом с «Конструктор»: живая погода (`WeatherProvider`), BT, Wi-Fi, громкость, заряд телефона по BT (`devSimulatePhoneBattery`).
  - Непрозрачная подложка `PersistentStatusBar` вне главного экрана, полная дата (`EEEE, d MMMM yyyy`), пилюли последних приложений в стиле громкости, мгновенная синхронизация громкости (`ShadeController.volumeLevel` + `VOLUME_CHANGED_ACTION`), центральный `CenterVolumePopupOverlay` с mute/restore на динамике.
  - Из шторки убрано переключение плееров (смена — только в виджете); `MediaControllerHub` запоминает `last_media_package` и запускает его при тапе на Play.
  - Кнопка «Очистить все» приведена к стилю кнопок шапки.
- **Матово-белый акцент (`AutoLauncherTheme.kt`, `SettingsDialog.kt`, `Cc4TelemetryPage.kt`, `SettingsRepository.kt`)**:
  - В `ACCENT_PRESETS` (13 цветов) добавлен `0xFFE2E8F0L` («Матовый белый»).
  - Добавлены `style.onAccent` и `style.isLightAccent` (BT.709): контрастный тёмный текст `0xFF0F172A` на плитках, слайдерах, превью `Wi-Fi / Вкл.`, кнопке «Выбрать», `SegmentedPillRow` и Material 3 `onPrimary`.
  - Сброшен ключ DataStore `brightness_white_slider` → `white_controls_style` (`false` по умолчанию).
- **Погода и «Для разработчиков»**:
  - Новый [WeatherProvider.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/core/src/main/kotlin/com/autolauncher/core/weather/WeatherProvider.kt) (Open-Meteo без ключа, `Dispatchers.IO`, кэш 20 мин) подключён к шапке шторки и `WeatherCard()`.
  - Во вкладке «Система» создана секция **«Для разработчиков»**: перенесена эмуляция OBD2 (`obdEmulationEnabled`) и добавлен тумблер `devSimulatePhoneBattery`.
- **Док, карты, плеер (`AlwaysOnDockService.kt`, `MapHostCard.kt`, `MediaWidgetCard.kt`, `VirtualDisplayHost.kt`)**:
  - Непрозрачная подложка под `dockBgBrush` скрывает системную кнопку `◄` из `NavigationBar0`.
  - В `MapHostCard` оставлены только круглые иконки `34.dp`; нижняя полоса `MediaWidgetCard` переделана 1:1 под `MapHostCard` (круглые иконки + `OpenInFull`).
  - В `VirtualDisplayBridge`: `removeStacksForPackage()` перед `am start --display` устраняет тост `"App does not support launch on secondary displays."` в Organic Maps; `launchEpochBySlot` + `openFullscreenOnMainDisplay()` чинят разворачивание Google Maps; `ON_RESUME` → `ensureLaunchedOnDisplay()` убирает чёрный экран при возврате домой.

## Проверка реальной прошивки Teyes CC3 (`FLASH_READY/6315_1.zip`, 2026-12-25)
- База: `SPRD/ums512_1h10_Natv/ums512_1h10:10/QP1A.190711.020/35509:user/release-keys` (Android 10, API 29, `arm64-v8a`, `Magisk v27.0` + `LSPosed v1.9.2-7024-zygisk-release` от `surfer63`).
- `services.jar` проверен через `dexdump`: **все 4 сигнатуры `AutoLauncherDockHook` совпадают 1:1**:
  - `com.android.server.wm.DisplayPolicy.navigationBarCanMove()Z` (`public`)
  - `com.android.server.wm.DisplayPolicy.navigationBarPosition(III)I` (package-private)
  - `com.android.server.wm.DisplayPolicy.prepareAddWindowLw(WindowState, LayoutParams)I` (`public`)
  - `com.android.server.policy.PhoneWindowManager.checkAddPermission(LayoutParams, int[])I` (`public`)
- `SprdDisplayPolicy` и `SprdPhoneWindowManager` **не переопределяют** ни один из этих 4 методов.
- Важно в `framework-res.apk`: `navigation_bar_height* = 140px`, `status_bar_height* = 60px`, `navigation_bar_width = 48dp` (`default`) и **`300dp` (`land`)** — обязательно держать активным `AutoLauncherNoStatusBarOverlay` (`priority="999"`, `navigation_bar_width = 58dp`, `status_bar_height* = 34dp`, `navigation_bar_height* = 0dp`).
- Важно в `product.img/overlay`: найден штатный `framework-res_navbar_rro.apk` (`android.overlay.navbar`, `priority=5`, `config_showNavigationBar = false`)! В `AutoLauncherNoStatusBarOverlay` (`priority="999"`, `isStatic="true"`) добавлен [bools.xml](file:///d:/Dev/Projects/Tools/AutoLauncher/magisk/autolauncher-no-statusbar/overlay/res/values/bools.xml) с `<bool name="config_showNavigationBar">true</bool>` и APK пересобран, чтобы нативный резерв `58dp` справа работал на Teyes CC3 гарантированно.
- В `AlwaysOnDockService.kt` добавлена непрозрачная подложка под `dockBgBrush`, чтобы системная кнопка `◄` из `NavigationBar0` не просвечивала сквозь док.
- В `MediaListenerService.kt` заглушка `"Выберите плеер ниже"` заменена на `"Запустите плеер или нажмите Play"`.

## Обновление 2026-12-28 (курс: замена `com.android.launcher8` в оригинальной CC3 RU-2025.11.20 / `42109`)
- **Новый вектор архитектуры**:
  - `AutoLauncher` ставится **только с root (через Magisk)** поверх оригинальной прошивки `CC3 RU-2025.11.20` (`42109`).
  - Фокус: **оболочка рабочего стола** + **наша шторка с возможностью переключиться на оригинальную шторку Teyes (`SystemUI_2`)**. Остальное (в т.ч. разделение экрана Teyes, системные приложения `com.syu.*`) остаётся родным; разделение экрана просто поправляем, а системные приложения Teyes дёргаем из лаунчера.
  - Тестирование ведётся на ПК в `emulator-5554`.
- **Разобрана прошивка `CC3 RU-2025.11.20` (`42109`, `System20251020-0925`)** → полный отчёт сохранён в [docs/teyes-cc3-42109.md](file:///d:/Dev/Projects/Tools/AutoLauncher/docs/teyes-cc3-42109.md):
  - Штатный лаунчер в `config.txt`: `ro.fyt.launcher = com.android.launcher8`.
  - В `services.jar` (`42109`) все 4 сигнатуры `AutoLauncherDockHook` совпадают 1:1; `SprdDisplayPolicy` и `SprdPhoneWindowManager` их не переопределяют.
  - `SystemUI_2.apk` использует стандартный Android 10 `stackdivider` (`ForcedResizableInfoActivity`) + `com.syu.util.DataProvider`.
  - Выписаны защищённые процессы из `skipkillapp.prop`, `pwctl_config.xml` и полная таблица всех пакетов/активностей из `elable.img`.
  - Временные распакованные образы лежат в `D:\Files\Temp\cc3_42109` (вне репозитория).
- **Реализован первый пакет правок под оригинальную CC3 RU-2025.11.20**:
  - Создан единый реестр [TeyesSystemApps.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/core/src/main/kotlin/com/autolauncher/core/util/TeyesSystemApps.kt) со всеми пакетами/активностями `elable.img`, `HOME_LAUNCHERS` (`com.android.launcher8`, `com.android.launcher6`, `com.android.launcher4`, ...) и `CORE_PROTECTED_PACKAGES` (из `skipkillapp.prop`).
  - `SystemUtils.findFallbackHomePackage()` и `RecentAppsTracker.PROTECTED_PACKAGES` переведены на `TeyesSystemApps`.
  - Видимое имя и UI-тексты переименованы из `AutoLauncher` / `Tiida C11` / `HR15DE` в обобщённое **`AutoLauncher`** / `CC3` (`strings.xml`, `AndroidManifest.xml`, `media/AndroidManifest.xml`, `GistLogUploader.kt`, `AlwaysOnDockService.kt`, `ShadeOverlayService.kt`, `MediaListenerService.kt`, `MockElm327Provider.kt`, `LauncherScreen.kt`, `ObdLogbookOverlay.kt`, `TelemetryCard.kt`, `SettingsDialog.kt`). `applicationId` пока сохранён `com.autolauncher` (чтобы не сломать ключи/ADB-права/Vector scope).
  - В `SettingsDialog.kt` добавлен переключатель **«Шторка AutoLauncher» / «Оригинальная Teyes»** + кнопка **«Штатный лаунчер»** (`com.android.launcher8`); в `ShadeOverlayService.kt` добавлен `restoreSystemShade(context)` и надёжный `Thread` для `blockSystemShade`.
- **Обновлён Magisk-модуль и проведена проверка в `emulator-5554`**:
  - В `magisk/autolauncher-no-statusbar/` обновлены `module.prop` (`v2.0`, `AutoLauncher CC3 Integration`), `service.sh` (добавлена защита от OOM `oom_score_adj = -1000`, убран безусловный `cmd statusbar disable-for-setup true`), добавлены `system/etc/permissions/privapp-permissions-com.autolauncher.xml` и `system.prop` (с закомментированным `ro.fyt.launcher=com.autolauncher`). Переупакован `magisk/AutoLauncherNoStatusBar-magisk.zip` (`8785` байт).
  - `Teyes_CC3_API29` (`emulator-5554`) запущен как daemon-процесс (`-gpu host`), установлен свежий `app-full-debug.apk`:
    - `mStable=[0,34][1222,720]`, `mOverscan=[0,0][1280,720]`, `mNavigationBarPosition=2`.
    - Активны `AlwaysOnDockService`, `ShadeOverlayService`, `MediaListenerService`.
    - Vector: `com.autolauncher 10146 enabled`.
    - В `logcat` ошибок (`AndroidRuntime:E`, `AutoLauncher/App:E`, `AutoLauncher/ShadeOverlay:E`) нет.
  - Проверены вживую в `emulator-5554`:
    - **Оригинальная шторка `SystemUI`**: после `cmd statusbar disable-for-setup false && cmd statusbar expand-notifications` раскрывается штатно (`emu_orig_shade.png`).
    - **Штатный Android 10 Split Screen** (`Settings` + `Chrome` через `windowingMode 3/4`): делитель встал ровно по центру доступной области (`0..606` + `606..616` + `616..1222`), сверху наш статус-бар `34dp`, справа док `58dp` — без наложения и обрезания UI (`emu_split2.png`).
- **Создан и проверен mock-стенд Teyes CC3 для эмулятора** ([install_teyes_mocks.py](file:///d:/Dev/Projects/Tools/AutoLauncher/scripts/install_teyes_mocks.py)):
  - Собирает (через `javac`/`d8`/`aapt2`/`apksigner`) и ставит 10 лёгких APK-заглушек с точными `packageName` и `Activity` из `CC3 RU-2025.11.20` (`42109`): `com.android.launcher8` (с `HOME`), `com.syu.settings`, `com.syu.canbus`, `com.syu.radio`, `com.syu.bt`, `com.syu.eq`, `com.syu.carlink`, `com.syu.rearcamera`, `com.teyes.carkit`, `com.tpms3` (удаление: `--uninstall`).
  - После перезагрузки `emulator-5554` проверены: автоскрытие статус-бара и дока на `com.syu.rearcamera` (`emu_mock_cam.png`) и возврат оверлеев + работа `com.android.launcher8` (`emu_mock_launcher8.png`).
- **Обновлён правый док (`58dp`), статус-бар и Bluetooth**:
  - [AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt): перекомпонован с `Arrangement.SpaceBetween` — верх (`Home`, `Back`, `Сплит-скрин`, `Шторка`), центр (3 последних приложения с живыми иконками из `RecentAppsTracker` + fallback на `Навигатор`/`Музыка`/`Телефон`), низ (`Приложения`, `Настройки`). `DockAction.CALL` переведён на `TeyesSystemApps.BLUETOOTH`.
  - [ShadeOverlayService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayService.kt) и [LauncherSettings.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/core/src/main/kotlin/com/autolauncher/core/model/LauncherSettings.kt): убрано дублирование 3 последних приложений из верхнего статус-бара.
  - [ShadeOverlayPanel.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayPanel.kt) и [ShadeOverlayService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayService.kt): нажатия на Bluetooth переведены на `TeyesSystemApps.launch(context, TeyesSystemApps.BLUETOOTH)`.
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 43s`, визуально проверено на `emulator-5554` (`emu_new_dock.png`).
- **Доводка правого дока (`58dp`): дизайн, клики и нативный Split Screen** ([AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt)):
  - Единая поверхность со шторкой (`#14171D` / `#F8FAFC`) + тонкий разделитель `1.dp` слева; убраны плашки и рамки под иконками последних приложений, убран тяжёлый серый ховер.
  - Кликабельная зона расширена на всю ширину `58dp` (`indication = null`), добавлен `dockIconCache`, `ShadeDockButton` и `DockRecentAppsSection` вынесены в отдельные composable, `Back` сразу закрывает шторку или шлёт `input keyevent 4` без лишнего `getForegroundPackage()`.
  - `DockAction.SPLIT` теперь запускает **нативный Android 10 / Teyes Split Screen** (`am start --display 0 --windowingMode 3/4` для 2 последних сторонних приложений, иначе системный `Recents` / `KEYCODE_APP_SWITCH = 187`).
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 31s`; визуально проверены `emu_dock_v2.png` и `emu_dock_split.png`.
- **Выбор пары для Split Screen, экран «Открытые окна» и индикатор активного приложения в доке** ([AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt)):
  - В правый док добавлена кнопка **«Открытые окна»** (`DockAction.RECENTS` → `RecentsOverlay`: переход в любое окно, закрытие по одному, «Выгрузить все», ОЗУ, «Системные»).
  - В центре дока отображается активное стороннее приложение + последние (до 3); у активного справа тонкая полоска-индикатор `3×18dp` в цвете акцента.
  - Кнопка **«Сплит-скрин»** теперь открывает `SplitPickerOverlayContent` (выбор Левого и Правого окна с автоподстановкой активного приложения, кнопкой «Открытые окна» и «Открыть 50/50» → нативный `am start --display 0 --windowingMode 3/4`).
  - Пойман и исправлен краш `ViewTreeLifecycleOwner not found from FrameLayout` (владелец жизненного цикла перенесён на `host`).
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 27s`; визуально проверены `emu_dock_v3.png`, `emu_split_picker.png` и `emu_recents.png` (без ошибок в `logcat`).
- **Доводка дока, Split Screen, звука и адаптивности**:
  - Кнопка **«Громкость»** убрана из закрытого статус-бара ([LauncherSettings.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/core/src/main/kotlin/com/autolauncher/core/model/LauncherSettings.kt), [ShadeOverlayService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayService.kt)) и перенесена в правый док (`ShadeController.toggleVolumePopup()`).
  - Кнопка **«Домой»** больше не горит при открытом стороннем приложении или активном сплите (`isHomeActive`).
  - В `DockController` добавлен `pendingAction` + `consumePendingAction()` — **«Приложения»**, **«Открытые окна»**, **«Настройки»** срабатывают с первого тапа даже из фона ([LauncherScreen.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/LauncherScreen.kt)).
  - В [AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt): `_activeSplitPair` показывает **оба** приложения сплита в доке; **долгое нажатие** на любую иконку в центре дока закрывает приложение (`forceStopApp` + `RecentAppsTracker.remove`); в `SplitPickerOverlayContent` добавлены выбор пропорции **`40/60 · 50/50 · 60/40 · 70/30`**, кнопка **«Выйти из сплита»** и очистка `VirtualDisplay`-задач перед стартом сплита.
  - Адаптивные сетки в [RecentsOverlay.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/RecentsOverlay.kt) (`GridCells.Adaptive(210.dp)`) и `SplitPickerOverlayContent` (`fillMaxWidth(0.76f).widthIn(max = 760.dp)`, `GridCells.Adaptive(104.dp)`).
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 42s`; проверены `emu_v4_home.png`, `emu_v4_split_picker.png`, `emu_v4_apps.png` (без новых крашей).
  - *Известный нюанс Android 10*: пустой стек `split-screen-primary` (как `Stack id=48` в эмуляторе) не удаляется через `am stack resize-docked-stack` / `am stack remove` — для полного выхода без перезагрузки SystemUI нужно вызывать `IActivityTaskManager.dismissSplitScreenMode(true)` через Shizuku/Xposed/reflection.
- **Реализован и проверен 100% надёжный выход из Split Screen (`DISMISS_SPLIT`)**:
  - В [AutoLauncherDockHook.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/app/src/main/java/com/autolauncher/xposed/AutoLauncherDockHook.kt) добавлен системный receiver для `com.autolauncher.action.DISMISS_SPLIT` (регистрируется после `ActivityManagerService.systemReady`, берёт `ActivityTaskManagerService` из `ams.mActivityTaskManager` и вызывает `dismissSplitScreenMode(true)` — сигнатура `(Z)V` проверена в `services.jar` из `CC3 RU-2025.11.20 / 42109`).
  - В [AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt) `exitNativeSplitScreen()` шлёт `DISMISS_SPLIT` (при нажатии «Домой» в сплите или «Выйти из сплита» в `SplitPickerOverlay`).
  - Проверено на перезагруженном `emulator-5554`:
    - `BEFORE`: `Stack id=1 [0,0][606,720]`, `Stack id=2 [616,0][1280,720]`
    - Лог Vector: `AutoLauncherDockHook: dismissSplitScreenMode(true) executed`
    - `AFTER`: все стеки мгновенно `[0,0][1280,720]`, рабочий стол `emu_dismiss_ok.png` чистый без чёрных/белых половин.
- **Исправлена работа дока при открытой шторке и крупный выход из сплит-скрина**:
  - [ShadeOverlayService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayService.kt): добавлен `FLAG_NOT_TOUCH_MODAL` в `makeShadeParams` и `makeVolumeParams`, чтобы окна шторки и звука не проглатывали касания по правому доку (`1222..1280`).
  - [AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt): кнопка **«Выйти из сплит-скрина»** перенесена из шапки в крупную нижнюю кнопку (`48.dp`, `weight(1f)`) рядом с «Открыть …».
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 36s`; в `emulator-5554` проверено открытие (`emu_v5_open.png`) и повторное закрытие (`emu_v5_closed.png`) шторки с одной и той же кнопки в доке.
- **Toggle для всех пунктов дока, погода в закрытом статус-баре и ранний перехват свайпа шторки**:
  - [LauncherScreen.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/LauncherScreen.kt): `RECENTS`, `APPS`, `SETTINGS` работают как чистый toggle (повторное нажатие закрывает активный экран).
  - [ShadeOverlayService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayService.kt): добавлена живая погода (`WeatherProvider.state`, например `-8°`) в закрытый `PersistentStatusBar`; добавлен повторный `blockSystemShade(true)` в `onStartCommand` и немедленный вызов `onOpenShade()` в `onDragStart`, чтобы оригинальная шторка не промелькивала при свайпе.
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 31s`; проверено в `emulator-5554` (`emu_v6_home.png`, `emu_v7_open.png`, `emu_v7_closed.png`).
- **Перекомпонован правый док на 3 группы и исправлена подсветка экранов** ([AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt)):
  - **Меню** (все с подсветкой активного состояния): `Домой`, `Открытые окна`, `Сплит-скрин`, `Шторка`, `Приложения`, `Настройки`.
  - **Последние 3 приложения**: тап по неактивному — открывает; тап по уже активному — скрывает (возврат на рабочий стол без убийства процесса); долгое нажатие — принудительно закрывает.
  - **Действия** (внизу, без постоянной подсветки): `Громкость +`, `Громкость −`, `Назад`.
  - Подсветка теперь опирается на реальный `ShadeController.launcherForeground` (Lifecycle `MainActivity`), чтобы фоновый `OsmAnd` из `VirtualDisplay` не гасил `Домой` / `Открытые окна`.
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 31s`; визуально проверены `emu_v8_home.png` и `emu_v8_recents.png`.
- **Финальная компоновка правого дока и общая шкала громкости**:
  - В [ShadeOverlayService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/shade/src/main/kotlin/com/autolauncher/shade/ShadeOverlayService.kt) добавлен `ShadeController.showVolumePopup()` и синхронизация `CenterVolumePopupOverlay` с живым `ShadeController.volumeLevel`.
  - В [AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt): 4 чёткие группы с разделителями — **Панельки** (`Домой`, `Открытые окна`, `Сплит-скрин`, `Шторка`, `Громкость`, `Приложения`, `Настройки`) | **3 последних приложения** | **`+` / `−`** (с нашей шкалой) | **`Назад`**.
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 31s`; визуально проверено на `emulator-5554` (`emu_v9_vol.png`, `emu_v11_final_dock.png`).
- **Исправлены последние 3 приложения в доке** ([AlwaysOnDockService.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/launcher/src/main/kotlin/com/autolauncher/ui/AlwaysOnDockService.kt)):
  - `startCameraGuardLoop()` теперь реально записывает сторонние приложения (в т.ч. Google Maps) в `RecentAppsTracker`.
  - `launchPackageOnMainDisplay()` проверяет `displayId != 0`: если приложение/карта живёт в `VirtualDisplay`, делает `am force-stop` и запускает на `--display 0`.
  - Убрана добивка фальшивыми иконками (`Навигатор`/`Музыка`/`Телефон`): показывается ровно столько, сколько реально открыто (`1` → `1`, `0` → спокойная иконка `History`, открывающая «Открытые окна»).
  - Сборка `.\gradlew.bat :app:assembleFullDebug --no-daemon` → `BUILD SUCCESSFUL in 30s`; установка на `emulator-5554` прошла без ошибок в `logcat`.

## Как проверить / запустить
- Сборка: `.\gradlew.bat :app:assembleFullDebug --no-daemon`
- Эмулятор `emulator-5554` (`Teyes_CC3_API29`, `1280×720`) **запущен** с активными `Zygisk Next 1.5.3` + `Vector v2.2` (не закрывать!).
- Проверка хука: `adb shell "su -c '/data/adb/modules/zygisk_vector/cli log cat'"`
- Проверка нативного резерва: `adb shell "dumpsys window displays | grep -E 'mOverscan|mDisplayInfoOverscan|mNavigationBarPosition|mStable=|mDock='"`
- Проверка дока: `adb shell "logcat -d | grep AlwaysOnDockService"`
- Репозиторий НЕ является git-репозиторием.

## Обновление 2026-12-29 (упрощённое обновление, root-установка, диагностика, релиз v0.1.1)
- **GitHubUpdater (`updater/src/main/kotlin/com/autolauncher/updater/GitHubUpdater.kt`)**:
  - Зашиты дефолты `C0dece/AutoLauncher`; чтение `/releases?per_page=15` (в т.ч. pre-release) с fallback на `/releases/latest`.
  - Разрешена установка **любой** версии (`allowAnyVersion = true`: обновление, переустановка, откат).
  - Добавлена тихая root-установка `su -c "pm install -r -d -t -g ..."` с fallback на `FileProvider` + `ACTION_VIEW` (`InstallResult`).
- **Диагностика (`diagnostics/src/main/kotlin/com/autolauncher/diagnostics/GistLogUploader.kt`, `DiagnosticsScreen.kt`)**:
  - `DiagnosticsCollector` расширен: при наличии root собирает `logcat -t 500`, `ro.fyt.*` / `ro.build.*`, `dumpsys window displays`, `dumpsys activity services`, `Magisk`/`Vector` модули и логи, оверлеи и пакеты Teyes/SYU.
  - Добавлено сохранение полного отчёта в `Downloads/AutoLauncher_diag_*.txt` без токена Gist.
  - Кнопка отправки в Gist показывается только при заданном токене.
- **UI вкладки «Система» (`launcher/src/main/kotlin/com/autolauncher/ui/SettingsDialog.kt`)**:
  - Убраны поля `Owner`/`Repo` и обязательный ввод Gist-токена (спрятан в раскрывающийся блок «Токен Gist (необязательно)»).
  - Автоматическая проверка релизов при открытии вкладки и одна кнопка действия («Обновить до …» / «Переустановить …» / «Установить …»).
- **Скрипт сбора данных с ПК**: [pull_cc3_diag.ps1](file:///d:/Dev/Projects/Tools/AutoLauncher/scripts/pull_cc3_diag.ps1) (USB или Wi-Fi IP → `diag/cc3_<timestamp>/`, папка добавлена в `.gitignore`).
- **Релиз `v0.1.1` (`versionCode = 2`)**: собраны подписанные `app-full-release.apk` и `app-lite-release.apk` с `.sha256`, установлено и проверено на `emulator-5554`.

## Обновление 2026-12-29 (`v0.1.2`: всё в одном APK + фикс пропавшего дока)
- Найдены и исправлены причины появления стандартной панели Google без дока:
  1. `BootAndWakeReceiver.kt` не вызывал `AlwaysOnDockService.start(...)` после `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `ACC_ON`.
  2. RRO-оверлей (`34dp` / `58dp` / `config_showNavigationBar=true`) и включение `Vector` (`system/0`) не были встроены в APK.
- В `app/src/main/assets/magisk_bundle/` встроены `AutoLauncherNoStatusBarOverlay.apk` (`com.tiida.overlay.nostatusbar`), `module.prop`, `service.sh`, `privapp-permissions-com.autolauncher.xml`.
- Добавлен [RootSystemBootstrap.kt](file:///d:/Dev/Projects/Tools/AutoLauncher/core/src/main/kotlin/com/autolauncher/core/util/RootSystemBootstrap.kt): автовыдача прав + OOM `-1000`, автоустановка RRO-модуля в Magisk, автовключение модуля в `Vector` (`system/0`) и блок статуса/кнопок во вкладке «Система».
- Проверено на `emulator-5554` после перезагрузки: `mStable=[0,34][1222,720]`, `mOverscan=[0,0][1280,720]`, `mNavigationBarPosition=2`, док и статус-бар поднялись автоматически без единой ручной команды.
