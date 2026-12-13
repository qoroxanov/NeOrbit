# Audit fixes (2026-12-13)

Branch `feature/redesign`, not committed. Snapshot taken before the fixes: `git stash list` -> `redesign-before-audit-fixes`.

Check: `./gradlew testReleaseUnitTest assembleRelease` passes (6 tests). The app was installed and Home, Modules, Settings and Dynamic Island opened without a crash.

**Items 2, 3 and 4 change code inside system processes. They take effect only after a reboot and have not been tried on the phone yet.**

## Security

| # | Problem | Fix | Where |
|---|---------|-----|-------|
| 1 | A theme file could run any root command through `<id>` or a font file name | Id keeps only `A-Za-z0-9_-`, font name only plain characters | `theme/ThemeNames.java`, `theme/ThemeInstaller.java` |
| 2 | Any app could restart the phone with one broadcast | The receiver requires `STATUS_BAR_SERVICE` | `xposed/hooks/SoftRebootFrameworkHook.java` |
| 3 | Any app could show its own island or replace the clipboard | NeOrbit's own actions are registered separately with `STATUS_BAR_SERVICE` | `xposed/hooks/SystemEventsIslandHook.java` |
| 4 | Any app could open the call screen over the lock screen | The activity requires `STATUS_BAR_SERVICE` | `AndroidManifest.xml` |
| 6 | Installed font and background files were writable by everyone | `644` instead of `666` | `ThemeInstaller.java`, `AppBackgroundInstaller.java` |
| 9 | A zip entry with `../` could write outside its folder (Android 13 and older) | Such entries are skipped | `ThemeNames.safeEntry` |

Senders were checked on the phone: SystemUI, `com.vivo.systemuiplugin`, `com.vivo.upslide` and `com.android.incallui` all hold `STATUS_BAR_SERVICE`.

## Reliability

| # | Problem | Fix |
|---|---------|-----|
| 7 | A wrong value type in an imported settings file crashed the app on every start | A value whose type differs from the known one is skipped (`BackupTypes.java`) |
| 8 | Root commands could hang on an unread error stream; font removal ran on the UI thread | Streams are drained or discarded, removal is async (`ShellUtils.java`, `SoftRebootExecutor.java`, `SystemFontScreen.java`) |
| 10 | No tests | `app/src/test`: theme names, backup types, LRC parser, duplicate translation keys |

## Cleanup (about 2000 lines and 2 dependencies removed)

| # | What |
|---|------|
| 11 | Liquid Glass controls, the glass dialog, `backdrop` and `shapes` libraries, `*_material` drawables |
| 12 | The old Home layout, the hidden toolbar badge and the code that filled them |
| 13 | A test now fails on a repeated translation key. It found one: `vi.about_sec_thanks` |

Item 13 was done differently than proposed: moving about 4600 lines of translations into `strings.xml` would change how the in-app language switch works, and the test removes the real risk.

## Corrections to the audit report

- **Item 5 was wrong.** The theme script starts with `set -e`, so a failed copy already returns an error. Nothing was changed.
- **Item 6 was partly wrong.** `/data/bbkcore/theme` and `unlock` are world-writable as shipped by OriginOS (the stock theme app writes there), so their `777` stays.

## To check on the phone after a reboot

1. Power menu: the Soft Reboot slider and the long press on Reboot still restart the phone.
2. Flashlight island: a tap turns the torch off, the brightness buttons work.
3. SMS code island: a tap copies the code.
4. Installing or updating a module in LSPosed shows the NeOrbit island.
5. NeThemes: applying a local theme with a font still works.
