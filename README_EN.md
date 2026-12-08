<p align="center">
  <img src="docs/neorbit-logo.png" width="160" alt="NeOrbit">
</p>

# NeOrbit

**Language:** [Русский](README.md) | English

An LSPosed module for **OriginOS 5 / OriginOS 6** devices. It extends system features and adds interface customization. Based on [NeOrigin](https://github.com/NeFaniZzz/NeOrigin) by **NeFaniZzz**.

> Status: `0.1.0 beta` (some experimental features are marked as unstable in the app).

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

## Requirements

- Vivo / iQOO device on **OriginOS 5** or **OriginOS 6** (Android 9+ / `minSdk 28`, target SDK 34).
- **LSPosed** (Zygisk / Riru) or a compatible Xposed framework.
- **Root** (Magisk / KernelSU / APatch) for some features: themes, 144 Hz, restarting system services.

## Installation and setup

1. Install the APK and enable **NeOrbit** in your module manager (LSPosed or a compatible one).
2. In the scope, select the system packages: `android`, `com.android.systemui`, `com.vivo.systemuiplugin`, `com.vivo.upslide`, `com.bbk.launcher2`, `com.vivo.musicwidgetmix`, `com.vivo.aod`, `com.android.settings`, `com.google.android.googlequicksearchbox`, and others. System apps may need "show system apps" enabled.
3. Restart the phone or perform a Soft Reboot.
4. Open **NeOrbit** and configure the modules you need.

App interface languages: Russian, English, Vietnamese.

## Building from source

The project builds as one APK module (`:app`).

```bash
./gradlew assembleDebug
```

You need the Android SDK (platform 37, build-tools 35) and JDK 17. Set the SDK path in `local.properties`: `sdk.dir=...`.

## Author and origin

- **NeFaniZzz** is the author of the original project [NeOrigin](https://github.com/NeFaniZzz/NeOrigin).
- NeOrbit is a derivative of NeOrigin with a redesigned interface, security fixes and island improvements.

## License

The code is distributed under [LICENSE](LICENSE) (NeOrigin Non-Commercial License):
- Use, modification and redistribution are allowed with credit to the original project (**NeOrigin**) and its author (**NeFaniZzz**).
- Commercial use, selling, and inclusion in proprietary software are not allowed.

---

NeOrbit is based on [NeOrigin](https://github.com/NeFaniZzz/NeOrigin) by **NeFaniZzz**. The Liquid Glass effects come from [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by **Kyant0** (Apache-2.0, [license text](third_party/AndroidLiquidGlass-LICENSE.txt)).
