# .stitch/DESIGN.md — Точные дизайн-токены `MIGRATED COPY of TeyesCC3-Launcher`

Извлечено напрямую из `list_design_systems` (`assets/canvas_node_node_mcp-ds-node-assets3714684913762935492`) и сохранённых файлов `.stitch/screens/*.html` проекта **`projects/9514447636707987237`** (*Teyes CC4 Pro Launcher — Matte Graphite v2.0.0*).

> **Масштаб**: исходные HTML свёрстаны под `1600×900` (9-inch landscape). Целевой экран эмулятора и магнитолы Teyes CC3 — `1280×720` (коэффициент **`×0.8`**).

---

## 1. Фоны, градиенты и стекло (из `.cc4-wallpaper` / `.cc4-glass` / `.cc4-shade`)

| Токен / CSS-класс | Точное значение в HTML | Значение для Compose (`1280×720`) |
|---|---|---|
| `html, body` | `#0F1115` | `Color(0xFF0F1115)` |
| `.cc4-wallpaper` / `.cc4-graphite-bg` | `linear-gradient(180deg, #0F1115 0%, #141820 100%)` | `Brush.verticalGradient(0xFF0F1115, 0xFF141820)` |
| Верхнее радиальное свечение | `radial-gradient(ellipse 75% 45% at 50% 0%, rgba(56, 189, 248, 0.12) 0%, transparent 65%)` | `Brush.radialGradient(0xFF38BDF8.copy(0.12f) -> Transparent)` |
| `.cc4-glass` (фон) | `rgba(24, 28, 36, 0.72)` (`backdrop-filter: blur(22px)`) | `#181C24` @ `alpha = 0.72f` |
| `.cc4-glass` (рамка) | `1px solid rgba(255, 255, 255, 0.09)` | `1.dp`, `Color(0x17FFFFFF)` |
| `.cc4-glass` (радиус) | `24px` (док `!rounded-[28px]`) | `20.dp` (док `24.dp`) |
| `.cc4-glass` (тень) | `0 10px 30px rgba(0, 0, 0, 0.36)` | — |
| `.cc4-shade` (шторка) | `rgba(20, 23, 29, 0.96)`, `blur(32px)`, нижняя рамка `1px rgba(255, 255, 255, 0.10)`, нижние углы `28px` | `Color(0xF514171D)`, `border(1.dp, 0x1AFFFFFF)`, `bottomStart/bottomEnd = 28.dp` |
| `.shade-tile` | `#1B1F27`, рамка `1px rgba(255,255,255,0.07)`, радиус `20px` | `style.elevated`, `borderSubtle`, `18.dp` |
| `.shade-tile.active` | `rgba(56, 189, 248, 0.16)`, рамка `rgba(56, 189, 248, 0.55)` | `accent@16%`, `border accent@55%` |
| `.cc4-pill` | `rgba(255,255,255,0.08..0.11)`, рамка `1px rgba(255,255,255,0.06..0.07)` | `Color(0x1AFFFFFF)`, `borderSubtle` |
| Внутренние под-плитки | `rgba(255, 255, 255, 0.04..0.06)`, рамка `1px rgba(255, 255, 255, 0.07)` | `Color(0x0DFFFFFF)`, `Color(0x12FFFFFF)` |

---

## 2. Цветовая палитра (Hex / RGBA)

| Токен | Значение | Назначение |
|---|---|---|
| `primary` / `accent` | `#38BDF8` (`sky-400`) | Основной акцент, кольца, слайдеры, переключатели |
| `on-primary` | `#0B111A` / `#05070B` | Иконка/текст поверх сплошного `accent` |
| `primary-hover` / light | `#7DD3FC` / `#BAE6FD` | Текст и иконки на полупрозрачных акцентных плитках |
| `secondary` | `#CBD5E1` | Вторичные элементы |
| `background` / `surface-dim` | `#0F1115` | Верх фона |
| `surface-container` | `#141820` | Низ фона |
| `neutral` | `#181C24` | Базовый цвет `.cc4-glass` |
| `elevated` | `#1B1F27` | Контрастные вложенные блоки, плитки шторки, фоны датчиков |
| `text-primary` | `#FFFFFF` / `#F8FAFC` | Основной текст |
| `text-secondary` | `#94A3B8` | Подписи, метки, единицы измерения |
| `text-muted` | `#64748B` | Неактивные/отключённые метки |
| `success` | `#34D399` | Норма ОЖ/АКБ, Wi-Fi active, `0 DTC` |
| `warning` | `#FBBF24` | Внимание / ожидание |
| `error` | `#F87171` | Ошибка / перегрев / удаление |

---

## 3. Типографика (`Roboto Flex`, `tabular-nums`)

| Уровень | В HTML (`1600×900`) | В Compose (`1280×720`, `×0.8`) |
|---|---|---|
| `display-lg` | `48px`, `700` (цифровые часы `76px`/`300`, спидометр `104px`/`300`) | `36–48sp` (`Light`/`Bold`) |
| `headline-lg` | `32px`, `700` | `24–26sp`, `SemiBold/Bold` |
| `headline-md` | `24px`, `600` (часы статус-бара `26px`) | `19–20sp`, `SemiBold` |
| `title-lg` | `18px`, `600` | `14–15sp`, `SemiBold` |
| `body-md` | `15px`, `400` | `12–13sp`, `Normal/Medium` |
| `body-sm` | `13px`, `400` | `11–12sp`, `Normal` |
| `label-sm` | `11px`, `500` | `9–10sp`, `Medium` |

---

## 4. Геометрия App-Shell, отступы и радиусы

| Элемент | В HTML (`1600×900`) | В Compose (`1280×720`) |
|---|---|---|
| Высота статус-бара | `72px`, `px-6` (`24px`) | `48.dp`, `paddingHorizontal = 16.dp` |
| Пилюли статус-бара | `h-12` (`48px`), `rounded-full` | `32.dp`, `RoundedCornerShape(999.dp)` |
| Ширина правого дока | `132px`, `!rounded-[28px]`, `py-3 px-2.5` | `92.dp`, `RoundedCornerShape(24.dp)` |
| Кнопки дока | 9 кнопок (3 системные \| 4 приложения \| 2 утилиты), `rounded-[18px]` | 5–9 кнопок с иконкой `22.dp` + подписью `11.sp`, `rounded(15.dp)` |
| Межкарточный зазор | `14px`–`16px` (`gap-3.5` / `gap-4`) | `12.dp` |
| Радиусы `sm / DEFAULT / md / lg / xl / full` | `12 / 16 / 20 / 24 / 28 / 9999px` | `10 / 14 / 16 / 20 / 24–28 / 999.dp` |
| Слайдеры шторки | `h-[70px]`, `rounded-[20px]`, fill `sky-500/35`, `border-r-2 sky-400` | `58.dp`, `rounded(18.dp)`, fill `accent@35%`, `2.dp accent` |
| Тумблеры настроек | `68×36px`, ползунок `30px`, вкл. `#38BDF8` | Стандартный M3 `Switch` с акцентом `#38BDF8` |
| Ползунки настроек | трек `16px`, бегунок `32px` `#38BDF8` с `border: 3px #fff` | `Slider` с `accent` |
| Индикатор страниц | `w-2.5 h-2.5 rounded-full` (`bg-white` / `bg-white/35`) | `9.dp` (`White`) / `7.dp` (`White@35%`) |
