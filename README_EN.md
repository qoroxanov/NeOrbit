<p align="center">
  <img src="docs/neorbit-logo.png" width="160" alt="NeOrbit">
</p>

# NeOrbit

**Language:** [Русский](README.md) | English

An LSPosed module for **OriginOS 5 / 6 / 7** devices. It extends system features and adds interface customization. Based on [NeOrigin](https://github.com/NeFaniZzz/NeOrigin) by **NeFaniZzz**.

> Version: `1.0.4` (some experimental features are marked as unstable in the app).

## New in 1.0.4
- New interface: monochrome style, light, dark and system themes, 6 colors, favorite modules on Home.
- Liquid Glass is gone from the app's own screens; the glass on the home screen (icons, widgets, dock) stays.
- Beta: liquid glass under the widgets of any app; the widget stack pages with a swipe.
- Lane player: island, like from the island, lyrics.
- Security fixes (commands from a theme file, open receivers), see [docs/AUDIT_FIXES.md](docs/AUDIT_FIXES.md).

## Features

### Dynamic Island (Origin Island / SuperX)
- **Third-party players**: music from third-party players in the Dynamic Island, on the lock screen and AOD (`Spotify`, `Yandex Music`, `VK`, etc.).
- **Like in Yandex Music**: the "Like" button on the island works with Yandex Music and stays in sync with the like state in the app.
- **3D cover flip**: animated flip of the track cover.
- **Download progress**: downloads from browsers, Google Play and download managers.
- **System events**: one-tap flashlight off, FlashCharge, Bluetooth TWS earbuds with battery level, camera and microphone indicators.
- **Notifications on the island**: timers and stopwatches, VoIP calls, taxi and delivery, SMS OTP codes with tap-to-copy.
- **Visual customization**: progress ring style, island edge glow, ambient spot glow, custom expanded-card background.

### Google Search and Circle to Search
- Launch **Circle to Search** by holding Home, the gesture bar, or from a Quick Settings tile.
- Unlock Live Translate in Circle to Search.
- Open **Google Assistant / Gemini** by holding the power button.

### Control center, shade and power menu
- **PowerMenu++**: extended power menu with a 4th slider.
- **CenterMenu++**: quick 144 Hz switch (also as a QS tile) and sensor / MEMC settings.
- **Shade and status bar**: blur radius for the shade and control center, seconds in the status-bar clock.

### System customization
- **NeThemes**: install local `.itz` / `.zip` themes with selectable components and theme history.
- **App backgrounds**: custom backgrounds for Settings, Contacts, Dialer, InCallUI and Messages.
- **System font**: replace the system font from `.ttf` / `.otf` with preview and history.
- **About phone**: custom banner and device info overrides.

### Root Actions
- **Soft Reboot** (restarts the Android runtime without a full reboot), restart of `SystemUI` and the music widget.

## Installation and requirements

### What you need

- A Vivo / iQOO device on **OriginOS 5** (Android 15), **OriginOS 6** (Android 16) or **OriginOS 7** (Android 17). The module is built around Vivo system apps (`com.vivo.systemuiplugin`, `com.bbk.launcher2`, etc.) and will not work on other ROMs.
- **Root** with Zygisk support: Magisk (built-in Zygisk), or KernelSU / APatch with a separate Zygisk module (NeoZygisk, ReZygisk or Zygisk Next). Root requires an unlocked bootloader.
- **Vector** (formerly JingMatrix/LSPosed) as the Xposed framework.

### Which LSPosed to use

| Variant | Android | Status |
|---|---|---|
| Original LSPosed (`LSPosed/LSPosed`) | 8.1 – 14 | Unmaintained, last release v1.9.2 (October 2023). **Not suitable for OriginOS 5, 6 and 7.** |
| **Vector** (`JingMatrix/Vector`, formerly `JingMatrix/LSPosed`) | 8.1 – 17 | Maintained. Android 16 support announced in v1.10.2, Android 17 added in v2.1. |

There is no separate method for Android 15 and 16: the mechanism is the same (Zygisk + Vector), you just need a current Vector build. Do not use Riru versions.

### Installation steps

1. Unlock the bootloader and get root (Magisk, KernelSU or APatch).
2. Enable Zygisk: in Magisk it is a toggle in settings. On KernelSU / APatch install NeoZygisk, ReZygisk or Zygisk Next. Do not run two Zygisk implementations at once.
3. Install the latest stable **Vector** release as a Zygisk module and reboot.
4. Install the NeOrbit APK and enable the module in the Vector manager.
5. In the scope, select the system packages: `android`, `com.android.systemui`, `com.vivo.systemuiplugin`, `com.vivo.upslide`, `com.bbk.launcher2`, `com.vivo.musicwidgetmix`, `com.vivo.aod`, `com.android.settings`, `com.google.android.googlequicksearchbox`, and others. System apps may need "show system apps" enabled.
6. Restart the phone or perform a Soft Reboot, then open **NeOrbit** and configure the modules you need.

Root is also needed for some features: themes, 144 Hz, restarting system services. If "Unmount modules" is enabled in KernelSU / BakaSU, turn it off for modules that hook apps (for example Yandex Music lyrics).

> Compatibility with specific OriginOS 5, 6 and 7 builds has not been verified on every device: the hooks use internal Vivo classes that may change between updates. If something does not work, open an issue with the LSPosed / Vector log.

App interface languages: Russian, English, Vietnamese.

## Building from source

The project builds as one APK module (`:app`).

```bash
./gradlew assembleDebug
```

You need the Android SDK (platform 37, build-tools 35) and JDK 17. Set the SDK path in `local.properties`: `sdk.dir=...`.

## Author and origin

- **NeFaniZzz** is the author of the original project [NeOrigin](https://github.com/NeFaniZzz/NeOrigin), on which NeOrbit is based.
- **qoroxanov (Murodbek)** is the author of NeOrbit: redesigned interface, island, Liquid Glass, CIS navigation and transport, messengers, song lyrics, OriginOS 7 live glass.

## Acknowledgements

- **NeFaniZzz** — NeOrigin.
- **Kyant0** — [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) (Apache-2.0): the reference for the glass look in early builds; its code is no longer used in this repository.
- **The author of OriginOS Studio** — the OriginOS 7 "live glass" specification (widgets and dock). Only the specification was used; no Studio code was used.
- overrtech, NeFaniZzz, ProjectEVA02, ChihHreka, oosthemes, iqoofurry, a3xagon — help and ideas.
- Testers: ChihHreka, Aromat4chai.

## Attribution

When you use, fork or redistribute NeOrbit you must credit **NeOrigin (NeFaniZzz)** as the original project, **NeOrbit (qoroxanov, Murodbek)** as the author of the modifications, the third-party components listed in [NOTICE](NOTICE) and everyone in the Acknowledgements. Keep LICENSE and NOTICE with every copy; in a built app the credit must be visible to the user (for example on an About screen).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Third-party components are listed in [NOTICE](NOTICE). Vulnerabilities: [SECURITY.md](SECURITY.md); community rules: [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## License

Apache License 2.0, see [LICENSE](LICENSE). Fully open source: use, modify and redistribute, commercially too, provided the [NOTICE](NOTICE) file crediting **NeFaniZzz (NeOrigin)** and **qoroxanov (NeOrbit)** is kept. The original NeOrigin was previously under the NeOrigin Non-Commercial License; NeFaniZzz agreed to relicensing on condition that the author's credit is preserved. vivo, OriginOS, Yandex, 2GIS and other names and trademarks belong to their owners; the project is unofficial.

---

NeOrbit is based on [NeOrigin](https://github.com/NeFaniZzz/NeOrigin) by **NeFaniZzz**.
