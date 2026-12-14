# Changelog

## Unreleased

## 0.1.0 — 2026-12-14

- `SystemGlassTint` (`glass-tint`): the iOS 27 Liquid Glass tint preference as `StateFlow<GlassTint?>`,
  read from UIKit's defaults and re-read on its Darwin notification; `null` on every other platform.
- `rememberSystemGlassTint()` (`glass-tint-compose`).
- iOS 26.1 to 26.x: the Clear / Tinted switch, as amount 0 or 1.
