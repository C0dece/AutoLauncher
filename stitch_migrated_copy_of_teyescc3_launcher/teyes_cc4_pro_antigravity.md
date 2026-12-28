# Teyes CC4 Pro Launcher — Пакет выгрузки в Antigravity

Целевой проект: автомобильный Android-лаунчер для ГУ **Teyes CC3** (`1600×900`, 9" горизонтальный экран, крупные тач-зоны) под **Nissan Tiida C11 2011 (HR15DE 1.5, CVT, FWD)**.

---

## 1. Как выгрузить проект из Stitch в Antigravity
1. На верхней панели Stitch нажмите **Export** (`Cmd/Ctrl + Shift + E`) → **ZIP**.
2. В скачанном архиве откройте папку `screens/` — актуальная каноническая сборка состоит из **22 экранов** с префиксом `cc4-pro-*` и файла `DESIGN.md`.
3. Папки с хеш-именами (`0ebc1130...`, `34bc6ef5...` и т.д.) и ранние черновики (`cc4-home`, `cc4-quick-shade`, `cc4-settings`) — это **архив/предыдущие итерации**, их не нужно переносить в продакшен-сборку Antigravity.

---

## 2. Канонические экраны (22 шт., `screens/cc4-pro-*`)

### Главный экран, навигация и многозадачность
| № | Папка и файл | Назначение |
|---|---|---|
| 1 | `screens/cc4-pro-home/TeyesCC4ProHome.html` | **Главный экран (1:1)** — часы + маршрут, плотное FM-радио, сетка 2×2 (Погода, Бортжурнал, Спидометр, Регистратор), OBD Live (Mode 01 + ATRV), Текущая поездка (Сегодня / Прошлая + бак + прогрев) |
| 2 | `screens/cc4-pro-app-drawer/TeyesCC4ProAppDrawer.html` | **Меню приложений** — плотная сетка `8×4` (32 приложения, без TPMS) |
| 3 | `screens/cc4-pro-recents/TeyesCC4ProRecents.html` | **Задачи (Recents)** — менеджер открытых приложений и RAM (8 ГБ) |
| 4 | `screens/cc4-pro-split/TeyesCC4ProSplitScreen.html` | **Разделённый экран (Split-Screen)** — Навигатор + Музыка/Телеметрия |
| 5 | `screens/cc4-pro-split-presets/TeyesCC4ProSplitPresets.html` | **Пресеты Split-Screen** — адаптивный виджет `12×6` быстрого запуска пар приложений |

### Телеметрия, учёт и виджеты (Nissan Tiida C11 HR15DE)
| № | Папка и файл | Назначение |
|---|---|---|
| 6 | `screens/cc4-pro-telemetry/TeyesCC4ProTelemetry.html` | **Телеметрия HR15DE** — живые данные ECU Mode 01 + `ATRV`, без вымышленных датчиков |
| 7 | `screens/cc4-pro-obd-journal/TeyesCC4ProOBDJournal.html` | **Бортовой журнал (OBD Учёт)** — 4 вкладки: Поездки, Расход и заправки, Диагностика ECU/DTC, Обслуживание/ТО |
| 8 | `screens/cc4-pro-widgets-tiida-hr15de/TeyesCC4ProWidgetsTiidaHR15DE.html` | **Виджеты Tiida HR15DE** — сетка `12×6` специализированных OBD2-карточек |
| 9 | `screens/cc4-pro-widgets-obd2/TeyesCC4ProWidgetsOBD2.html` | **Виджеты OBD2** — базовый набор `12×6` |
| 10 | `screens/cc4-pro-widgets-universal/TeyesCC4ProWidgetsUniversalMedia.html` | **Универсальные виджеты** — MediaSession, GPS-скорость, быстрый запуск навигации |
| 11 | `screens/cc4-pro-widget-picker/TeyesCC4ProWidgetPicker.html` | **Каталог виджетов** — WYSIWYG-каталог из 19 доступных виджетов |
| 12 | `screens/cc4-pro-edit/TeyesCC4ProEditMode.html` | **Конструктор рабочего стола** — режим редактирования сетки `12×6` |

### Шторки быстрого доступа
| № | Папка и файл | Назначение |
|---|---|---|
| 13 | `screens/cc4-pro-quick-shade/TeyesCC4ProQuickShade.html` | **Быстрая шторка (`4×2`)** — яркость, звук, беспроводные модули, режимы |
| 14 | `screens/cc4-pro-quick-shade-compact/TeyesCC4ProQuickShadeCompact.html` | **Компактная шторка (`5×2`)** — уплотнённая раскладка тумблеров |
| 15 | `screens/cc4-pro-quick-shade-obd2/TeyesCC4ProQuickShadeOBD2.html` | **Расширенная шторка OBD2** — шторка с мини-монитором HR15DE и кнопкой паузы ELM327 |
| 16 | `screens/cc4-pro-shade-edit/TeyesCC4ProShadeConstructor.html` | **Конструктор шторки** — настройка порядка и состава быстрых кнопок |

### Настройки (6 разделов)
| № | Папка и файл | Назначение |
|---|---|---|
| 17 | `screens/cc4-pro-settings-appearance/TeyesCC4ProSettingsAppearance.html` | **Внешний вид** — активная тема «Матовый графит» |
| 18 | `screens/cc4-pro-settings-layout/TeyesCC4ProSettingsLayout.html` | **Сетка и док-панель** — конфигурация `12×6` и 9-кнопочного правого дока |
| 19 | `screens/cc4-pro-settings-audio-nav/TeyesCC4ProSettingsAudioNav.html` | **Аудио DSP и навигация** — выбор приложения навигации и микширования подсказок |
| 20 | `screens/cc4-pro-settings-auto/TeyesCC4ProSettingsAuto.html` | **Авто и OBD2** — USB ELM327, «Пауза для CVTz50», калибровка MAF `×1.04`, пороги оповещений |
| 21 | `screens/cc4-pro-settings-shade/TeyesCC4ProSettingsShade.html` | **Шторка и панель** — параметры верхней панели и шторки |
| 22 | `screens/cc4-pro-settings-system/TeyesCC4ProSettingsSystem.html` | **Система и память** — сведения об устройстве, автозапуск, бэкап профиля |

---

## 3. Единый визуальный контракт (Design Tokens)
- **Фон**: `#0F1115 → #141820` с верхним радиальным свечением `rgba(56, 189, 248, 0.12)`.
- **Единая полупрозрачная подложка карточек (`.cc4-glass`)**:
  - `background: rgba(24, 28, 36, 0.72)`
  - `backdrop-filter: blur(22px)`
  - `border: 1px solid rgba(255, 255, 255, 0.09)`
  - `border-radius: 24px`
  - `box-shadow: 0 10px 30px rgba(0, 0, 0, 0.36)`
- **Внутренние плитки**: `rgba(255, 255, 255, 0.04..0.06)`, рамка `1px solid rgba(255, 255, 255, 0.07)`.
- **Типографика**: `Roboto Flex` + `Material Symbols Outlined` + `tabular-nums` для всех числовых показателей.
- **Акцент и статусы**: `#38BDF8` (основной акцент), `#34D399` (норма), `#FBBF24` (внимание), `#F87171` (тревога).

---

## 4. Архитектурные требования для сборки в Antigravity (Android / Teyes CC3)
1. **Единый App-Shell**:
   - Верхний статус-бар: `72px` (слева — пилюли недавних приложений; справа — погода, BT/LTE/Wi-Fi, громкость, часы `26px`).
   - Правый универсальный док: `132px`, 9 кнопок (`Домой`, `Назад`, `Задачи` | `Карты`, `Музыка`, `Контакты`, `Вызов` | `Сплит`, `Настр.`).
2. **Честная телеметрия Nissan Tiida C11 (HR15DE, 2011) — только стандартный OBD2 Mode 01 + `ATRV`**:
   - **Используемые PIDs**: `01 0C` (RPM), `01 0D` (скорость), `01 05` (ОЖ), `01 0F` (темп. впуска), `01 10` (MAF г/с, коэф. `×1.04` для расхода), `01 11` (дроссель %), `01 04` (нагрузка %), `01 06/07` (STFT/LTFT %), `01 2F` (уровень топлива, если поддерживается ЭБУ, иначе расчёт по баку 52 л), `ATRV` (напряжение бортсети, В).
   - **Запрещено добавлять**: TPMS, полный привод (AWD), климат-контроль 22°C, температуру/давление масла CVT в фоновый Mode 01, время впрыска (мс) и ток утечки в мА.
3. **USB ELM327 и совместимость с CVTz50 / Car Scanner**:
   - Обязателен режим **«Пауза / Откл. USB ELM327»** в один тап (в шторке и настройках), освобождающий COM/USB-порт для сторонней диагностики вариатора (CVTz50).
4. **Медиа и навигация**:
   - Универсальный плеер через Android `MediaSessionManager` (Яндекс Музыка, Spotify, Poweramp, FM-радио Teyes).
   - Адаптивная сетка виджетов `12×6` без пустых вертикальных зон.
