# NeOrbit redesign: decisions

Status: monochrome concept implemented on `feature/redesign` (2026-12-13), not committed.

## Current direction (replaces the colored tiles)
- Source: Figma file "NeOrbit redesign". Black and white, soft cards, black status panel with the orbit motif; color only for status.
- Theme (system, light, dark) and accent color are chosen in Settings, "interface customization" (prefs `ui_theme`, `ui_accent`; overlays in `res/values/accents.xml`). Palette: `res/values*/colors.xml`, mirrored in `ui/neo/NeoTheme.kt`.
- Floating bottom bar: Home, Modules, Settings. Favorite tiles on Home are editable (pref `home_favorites`).
- One line-icon set: `res/drawable/ic_*.xml`.
- Liquid Glass / Material switch removed from Settings; plain controls only.

## Open
- Width and corner radius sliders and the "Compact / Detailed" switch from the mockup have no settings behind them yet (need hook work).
- Other module screens only got the new palette, their layout is unchanged.
- Glass code and the Backdrop library are removed, see `docs/AUDIT_FIXES.md`.

## Not in scope
- Hook behavior, island logic, theme installer.
- The call screen branch `feature/callscreen-overlay` (experimental, not merged).

## Reference
- Current screens: `app/src/main/java/com/neorbit/ui/screens/` (11 screens, about 4000 lines), shared helpers in `ui/UiHelper.java`.
