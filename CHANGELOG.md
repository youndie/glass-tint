# Changelog

## Unreleased

- `SystemGlassTint` (`glass-tint`): the iOS 27 Liquid Glass tint preference as `StateFlow<GlassTint?>`,
  read from UIKit's defaults and re-read on its Darwin notification; `null` on every other platform.
- `rememberSystemGlassTint()` (`glass-tint-compose`).
