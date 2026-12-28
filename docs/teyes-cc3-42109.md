# Разбор оригинальной прошивки Teyes CC3 (`CC3 RU-2025.11.20` / `42109`)

## Идентификация прошивки
- **Источник**: `d:\Files\Загрузки\CC3 RU-2025.11.20`
- **Build**: `SPRD/ums512_1h10_Natv/ums512_1h10:10/QP1A.190711.020/42109:user/release-keys`
- **FOTA version** (`elable/fota_build.prop`): `MK202511211012App20251120-161709System20251020-0925`
- **SDK**: Android 10 (API 29), `arm64-v8a`, `ums512_1h10` (`FYT7862`)
- **Штатный лаунчер** (`config.txt`): `ro.fyt.launcher = com.android.launcher8` (`190095008_cc3_com.android.launcher8.apk`, `Launcher` = `com.android.launcher8.Launcher`)
- **Связанные параметры `config.txt`**:
  - `persist.launcher.packagename =ru.yandex.yandexnavi`
  - `ro.lsec.accessibility=com.lsec.gesture/com.lsec.gesture.AccessibilityServiceGesture`
  - `ro.sf.swrotation=90`
  - `ro.fyt.splitscreen=0`
  - `sys.fyt.systemobd=true`, `persist.fyt.showweather=true`, `persist.fyt.showfloatradar=true`

## Проверка `services.jar` (`42109`) для `AutoLauncherDockHook`
Все 4 сигнатуры совпадают **1:1**, `SprdDisplayPolicy` и `SprdPhoneWindowManager` их не переопределяют:
- `com.android.server.wm.DisplayPolicy.navigationBarCanMove()Z`
- `com.android.server.wm.DisplayPolicy.navigationBarPosition(III)I`
- `com.android.server.wm.DisplayPolicy.prepareAddWindowLw(WindowState, LayoutParams)I`
- `com.android.server.policy.PhoneWindowManager.checkAddPermission(LayoutParams, int[])I`

В `services.jar` нет жёсткой привязки к `com.android.launcher8` или `ro.fyt.splitscreen`.

## Оверлеи в `product.img`
- `overlay/framework-res_navbar_rro.apk` → пакет `android.overlay.navbar`, ресурс `bool/config_showNavigationBar`
- `overlay/NavigationBarDynamicSupport.apk` → пакет `android.overlay.dynamicNavBar`, ресурс `bool/config_support_dynamic_navigation_bar`

Наш `AutoLauncherNoStatusBarOverlay.apk` (`priority="999"`, `isStatic="true"`) уже перекрывает `config_showNavigationBar = true` и задаёт `navigation_bar_width = 58dp`, `status_bar_height* = 34dp`, `navigation_bar_height* = 0dp`.

## `SystemUI_2.apk` (оригинальная шторка и split screen)
- Пакет: `com.android.systemui` (`versionCode=29`, `versionName=10`)
- Split screen: стандартный Android 10 `stackdivider` (`com.android.systemui.stackdivider.ForcedResizableInfoActivity`)
- Связь с FYT: `com.syu.util.DataProvider`

## Защита от выгрузки (`elable/app/skipkillapp.prop`)
Приоритетные процессы (`oom_adj` от `-15` до `-13`), которые нельзя убивать:
- `com.syu.ms = -15`, `com.syu.radio = -15`, `com.syu.carlink = -15`, `com.android.phone = -15`, `com.android.bluetooth = -15`
- `com.syu.ps = -14`, `com.syu.us = -14`, `com.syu.canbus = -14`, `com.syu.music = -14`, `com.syu.media = -14`, `com.fyt.screenbutton = -14`, `com.android.systemui = -14`, `com.android.launcher1..9 = -14`, `ru.yandex.yandexnavi = -14`, `com.syu.onlineradio = -14`, `com.syu.rightcamera = -14`
- `com.syu.dvr = -13`, `com.syu.odb = -13`

Для `AutoLauncher` в Magisk-модуле рекомендуется добавить `com.autolauncher = -14` (при необходимости через bind-mount `skipkillapp.prop` или `oom_score_adj` в `service.sh`).

## Ключевые системные приложения Teyes CC3 (`elable.img`)
| Назначение | Package | Launchable Activity |
|---|---|---|
| Штатный лаунчер CC3 | `com.android.launcher8` | `com.android.launcher8.Launcher` (HOME) |
| Запасные лаунчеры в образе | `com.android.launcher6`, `com.android.launcher4`, `com.android.launcher3` | HOME |
| Настройки магнитолы Teyes | `com.syu.settings` | `com.syu.settings.MainActivity` |
| Настройки авто / CAN | `com.syu.canbus` | `com.syu.canbus.ActivityLauncher` |
| Настройки кнопок руля | `com.syu.steer` | `com.syu.steer.Launch` |
| Радио FM (штатное) | `com.syu.radio` | `com.syu.radio.Launch` |
| Онлайн-радио Teyes | `com.syu.onlineradio` | `com.syu.onlineradio.MainActivity` |
| Bluetooth / звонки | `com.syu.bt` | `com.syu.bt.BtAct` |
| Эквалайзер / DSP | `com.syu.eq` | `com.syu.eq.activity.MainActivity` |
| Музыка (штатная) | `com.syu.music` | `com.syu.app.Activity_All` |
| Видео (штатное) | `com.syu.video` | `com.syu.video.main.VideoListActivity` |
| Галерея | `com.syu.gallery` | `com.syu.gallery.GalleryActivity` |
| Файловый менеджер | `com.syu.filemanager` | `com.syu.filemanager.FileManagerActivity` |
| Камера заднего вида / 4-cam | `com.syu.rearcamera` | `com.syu.fourcamera.act.ActFourCamera` |
| Передняя камера | `com.syu.frontvideo` | `com.syu.exdvr.ActivityLaunch` |
| Правая камера | `com.syu.rightcamera` | *(service/intent)* |
| DVR (Teyes CarKit) | `com.teyes.carkit` | `com.teyes.carkit.activity.MainActivity` |
| AUX | `com.syu.av` | `com.syu.av.ActivityLaunch` |
| Car Link 2.0 (CarPlay/AA) | `com.syu.carlink` | `com.syu.carlink.MainActivity` |
| TPMS | `com.tpms3` | `com.tl.tpms.activity.MainActivity` |
| Вентилятор охлаждения | `com.syu.fan` | `com.syu.fan.MainActivity` |
| Заставка часов | `com.syu.standby` | `com.syu.standby.MainActivity` |
| Teyes Spotify | `com.yf.teyesspotify` | `com.yf.teyesspotify.MainActivity` |
| Teyes Notice / Update | `ru.teyes.update` | `ru.teyes.update.MainActivity` |
| Teyes (оболочка/сервис) | `com.yf2.teyesview` | `com.yf2.teyesview.MainActivity` |
| Системные ядра FYT (НЕ трогать) | `com.syu.ms`, `com.syu.ps`, `com.syu.ss`, `com.syu.us`, `com.syu.sha`, `com.lsec.gesture`, `com.fyt.screenbutton` | *(фоновые сервисы)* |
