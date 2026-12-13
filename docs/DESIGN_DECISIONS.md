# NeOrbit redesign: decisions

Status: direction chosen, mockup not yet approved. Nothing is implemented.
Base: branch `opensource-prep`, version 1.0.3 (versionCode 92).

## Goal
A fully new interface for the NeOrbit APK that does not look like a generated template: no navy gradient, no glass cards, no cyan glow, no round "orb" icons.

## Locked decisions
- **Character:** flat, saturated colored tiles of different sizes, plus a live preview. Every module has its own solid color. No glass, no glow, no gradients.
- **Live preview:** module settings screens (first: Dynamic Island) show the real result at the top and update while a control moves.
- **Theme:** light and dark, follows the system. Both palettes designed, not inverted.
- **Technology:** Jetpack Compose in Kotlin, screen by screen. Xposed hooks and settings logic stay as they are. The Backdrop glass library is removed at the end, once nothing uses it.
- **Order:** Home, Modules, Dynamic Island first. The other 8 screens follow.

## Open
- Balance rule from the user: not too minimal, not maximalist. Round 2 (colored tiles, live preview) was still judged too minimal. Round 3 adds ghost glyphs on tiles, outline plus hard shadow, dashed outline for off modules, dot grid background, orbit motif, "recently in the island" block, process tags, two-state island preview. Needs approval before any code.
- Final palette per module, and the typeface pair.
- Whether `Localization*.java` stays as it is (about 2000 lines per language) or moves to string resources during the rewrite.

## Not in scope
- Hook behavior, island logic, theme installer.
- The call screen branch `feature/callscreen-overlay` (experimental, not merged).

## Reference
- Mockup (private artifact): https://claude.ai/artifact/1zG6eJXGLryMiPjWRUnCdG
- Current screens: `app/src/main/java/com/neorbit/ui/screens/` (11 screens, about 4000 lines), shared helpers in `ui/UiHelper.java`.
