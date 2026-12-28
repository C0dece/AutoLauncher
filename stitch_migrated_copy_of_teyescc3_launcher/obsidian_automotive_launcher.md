---
name: 'Teyes CC4 Pro Launcher — Matte Graphite'
description: 'Canonical design system for the Teyes CC3 / CC4 Pro automotive launcher tailored to Nissan Tiida C11 (2011, HR15DE 1.5, CVT, FWD) at 1600×900 (9-inch landscape).'
title: 'Teyes CC4 Pro Launcher — Matte Graphite'
version: 2.0.0
generated: false
colors:
  primary: '#38bdf8'
  on-primary: '#0b111a'
  primary-hover: '#7dd3fc'
  secondary: '#cbd5e1'
  accent: '#38bdf8'
  neutral: '#181c24'
  surface: 'rgba(24, 28, 36, 0.72)'
  surface-tile: 'rgba(255, 255, 255, 0.05)'
  on-surface: '#f8fafc'
  on-surface-variant: '#94a3b8'
  surface-dim: '#0f1115'
  surface-container: '#141820'
  background: '#0f1115'
  text-primary: '#ffffff'
  text-secondary: '#94a3b8'
  text-muted: '#64748b'
  border: 'rgba(255, 255, 255, 0.09)'
  outline: 'rgba(255, 255, 255, 0.07)'
  border-subtle: 'rgba(255, 255, 255, 0.05)'
  error: '#f87171'
  warning: '#fbbf24'
  success: '#34d399'
typography:
  display-lg:
    fontFamily: 'Roboto Flex'
    fontSize: 48px
    fontWeight: 700
    lineHeight: 1.1
  headline-lg:
    fontFamily: 'Roboto Flex'
    fontSize: 32px
    fontWeight: 700
    lineHeight: 1.2
  headline-md:
    fontFamily: 'Roboto Flex'
    fontSize: 24px
    fontWeight: 600
    lineHeight: 1.25
  title-lg:
    fontFamily: 'Roboto Flex'
    fontSize: 18px
    fontWeight: 600
    lineHeight: 1.3
  body-md:
    fontFamily: 'Roboto Flex'
    fontSize: 15px
    fontWeight: 400
    lineHeight: 1.4
  body-sm:
    fontFamily: 'Roboto Flex'
    fontSize: 13px
    fontWeight: 400
    lineHeight: 1.4
  label-sm:
    fontFamily: 'Roboto Flex'
    fontSize: 11px
    fontWeight: 500
    lineHeight: 1.35
rounded:
  sm: 12px
  DEFAULT: 16px
  md: 20px
  lg: 24px
  xl: 28px
  full: 9999px
spacing:
  unit: 8px
  xs: 4px
  sm: 8px
  md: 16px
  lg: 24px
  xl: 32px
---

# Teyes CC4 Pro Launcher — Design System (Matte Graphite)

## 1. Visual Surface Contract
- **Viewport**: `1600×900` landscape (9-inch Teyes CC3 / CC4 head unit ergonomic scale).
- **Canvas Background**: Linear gradient `#0F1115 → #141820` with radial top glow `rgba(56, 189, 248, 0.12)`.
- **Uniform Semi-Transparent Plate (`.cc4-glass`)**:
  ```css
  background: rgba(24, 28, 36, 0.72);
  backdrop-filter: blur(22px);
  -webkit-backdrop-filter: blur(22px);
  border: 1px solid rgba(255, 255, 255, 0.09);
  border-radius: 24px;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.36);
  ```
- **Inner Sub-Tiles**: `rgba(255, 255, 255, 0.04..0.06)` with `border: 1px solid rgba(255, 255, 255, 0.07)`.

## 2. Typography & Readability
- **Font Family**: `Roboto Flex` + `Material Symbols Outlined` + `font-variant-numeric: tabular-nums` for all live telemetry, speed, voltage, and trip counters.
- **Colors**:
  - Primary Text: `#FFFFFF` / `#F8FAFC`
  - Secondary Text: `#94A3B8`
  - Accent: `#38BDF8` (`sky-400`)
  - Semantic Status: Norm `#34D399`, Attention `#FBBF24`, Alert `#F87171`

## 3. Shared App-Shell Geometry
- **Top Status Bar**: `72px` height, `px-6`. Left: Recent app pills. Right: Weather, BT/Cellular/Wi-Fi, Volume pill, Clock (`26px`).
- **Right Universal Dock**: `132px` width, `.cc4-glass !rounded-[28px] py-3 px-2.5`, 9 touch-friendly buttons (`Домой`, `Назад`, `Задачи` | `Карты`, `Музыка`, `Контакты`, `Вызов` | `Сплит`, `Настр.`).
- **Adaptive Grid**: `12×6` widget layout (`14px` gap), zero empty vertical voids, dense telemetry and media cards.
