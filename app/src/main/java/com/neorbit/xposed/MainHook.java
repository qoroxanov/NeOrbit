package com.neorbit.xposed;

import com.neorbit.xposed.hooks.GoogleSearchHook;
import com.neorbit.xposed.hooks.IslandStyleHook;
import com.neorbit.xposed.hooks.MusicIslandHook;
import com.neorbit.xposed.hooks.PowerMenuHook;
import com.neorbit.xposed.hooks.SuperXNotificationHook;
import com.neorbit.xposed.hooks.SystemEventsIslandHook;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "NeOrigin";
    public static final String CORE_VERSION = com.neorbit.BuildConfig.VERSION_NAME;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        FileDiag.log("MainHook", "loaded pkg=" + lpparam.packageName + " proc=" + lpparam.processName);

        // Yandex Music gets only the lyrics hook, none of the system-wide ones below.
        if ("ru.yandex.music".equals(lpparam.packageName)) {
            com.neorbit.xposed.hooks.YandexLyricsHook.hook(lpparam.classLoader);
            return;
        }

        // Preload config on Application.onCreate
        try {
            XposedHelpers.findAndHookMethod(android.app.Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        android.app.Application app = (android.app.Application) param.thisObject;
                        if (app != null) {
                            ConfigReader.getConfig(app);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}

        // Manager app status hook
        if ("com.neorbit".equals(lpparam.packageName)) {
            try {
                Class<?> statusClass = XposedHelpers.findClassIfExists("com.neorbit.ModuleStatus", lpparam.classLoader);
                if (statusClass != null) {
                    XposedHelpers.findAndHookMethod(statusClass, "isCoreActive", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(true);
                        }
                    });

                    try {
                        XposedHelpers.findAndHookMethod(statusClass, "isCoreActive", android.content.Context.class, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                param.setResult(true);
                            }
                        });
                    } catch (Throwable ignored) {}

                    XposedHelpers.findAndHookMethod(statusClass, "isCoreHooked", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(true);
                        }
                    });

                    XposedHelpers.findAndHookMethod(statusClass, "getCoreVersion", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(CORE_VERSION);
                        }
                    });

                    try {
                        XposedHelpers.findAndHookMethod(statusClass, "getCoreVersion", android.content.Context.class, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                param.setResult(CORE_VERSION);
                            }
                        });
                    } catch (Throwable ignored) {}

                    XposedHelpers.findAndHookMethod(statusClass, "getHookedVersion", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            param.setResult(CORE_VERSION);
                        }
                    });

                    XposedBridge.log(TAG + ": Activated NeOrigin manager interface!");
                }
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Failed hooking NeOrigin status: " + t);
            }
            return;
        }

        // System-wide font hook
        try {
            com.neorbit.xposed.hooks.SystemFontHook.hook(lpparam);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": SystemFontHook failed: " + t);
        }

        // system_server hooks
        if ("android".equals(lpparam.packageName) &&
            ("android".equals(lpparam.processName) || "system_server".equals(lpparam.processName))) {
            GoogleSearchHook.hookFramework(lpparam);
            try { SystemEventsIslandHook.hookLsposedFramework(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": hookLsposedFramework failed: " + t); }
            try { com.neorbit.xposed.hooks.SoftRebootFrameworkHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": SoftRebootFrameworkHook failed: " + t); }
            return;
        }

        // SystemUI & Vivo SystemUI Plugin hooks
        if ("com.android.systemui".equals(lpparam.packageName) ||
            "com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            try { PowerMenuHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": PowerMenuHook failed: " + t); }
            try { SuperXNotificationHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": SuperXNotificationHook failed: " + t); }
            try { IslandStyleHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": IslandStyleHook failed: " + t); }
            try { SystemEventsIslandHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": SystemEventsIslandHook failed: " + t); }
            try { com.neorbit.xposed.hooks.DownloadIslandHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": DownloadIslandHook failed: " + t); }
            try { com.neorbit.xposed.hooks.ShadeBlurHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": ShadeBlurHook failed: " + t); }
            try { com.neorbit.xposed.hooks.AodMusicCoverHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": AodMusicCoverHook failed: " + t); }
            try { com.neorbit.xposed.hooks.MusicCoverFlipHook.hook(lpparam.classLoader); } catch (Throwable t) { XposedBridge.log(TAG + ": MusicCoverFlipHook failed: " + t); }
            try { com.neorbit.xposed.hooks.StatusBarClockHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": StatusBarClockHook failed: " + t); }
            if ("com.android.systemui".equals(lpparam.packageName)) {
                try { GoogleSearchHook.hookSystemUi(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": GoogleSearchHook failed: " + t); }
            }
            return;
        }

        // Vivo gesture bar
        if ("com.vivo.upslide".equals(lpparam.packageName)) {
            GoogleSearchHook.hookVivoUpslide(lpparam);
            return;
        }

        if ("com.vivo.card".equals(lpparam.packageName)) {
            return;
        }

        // Google App (CTS Live Translate)
        if ("com.google.android.googlequicksearchbox".equals(lpparam.packageName)) {
            GoogleSearchHook.hookGoogleApp(lpparam);
            return;
        }

        // Vivo Music Widget Mix
        if ("com.vivo.musicwidgetmix".equals(lpparam.packageName)) {
            MusicIslandHook.hook(lpparam);
            return;
        }

        // Settings, Contacts, Dialer, MMS
        if ("com.android.settings".equals(lpparam.packageName) ||
            "com.android.contacts".equals(lpparam.packageName) ||
            "com.vivo.contacts".equals(lpparam.packageName) ||
            "com.android.dialer".equals(lpparam.packageName) ||
            "com.vivo.dialer".equals(lpparam.packageName) ||
            "com.android.incallui".equals(lpparam.packageName) ||
            "com.android.phone".equals(lpparam.packageName) ||
            "com.android.mms".equals(lpparam.packageName) ||
            "com.vivo.mms".equals(lpparam.packageName)) {
            try {
                com.neorbit.xposed.hooks.AppBackgroundHook.hook(lpparam);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": AppBackgroundHook failed: " + t);
            }
            if ("com.android.settings".equals(lpparam.packageName)) {
                com.neorbit.xposed.hooks.AboutPhoneHook.hook(lpparam);
            }
            if ("com.android.incallui".equals(lpparam.packageName)) {
                try { com.neorbit.xposed.hooks.CallScreenHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": CallScreenHook failed: " + t); }
            }
            return;
        }

        // Battery health text in iQOO power saving ("Maximum battery capacity")
        if ("com.iqoo.powersaving".equals(lpparam.packageName)) {
            try { com.neorbit.xposed.hooks.BatteryHealthHook.hook(); } catch (Throwable t) { XposedBridge.log(TAG + ": BatteryHealthHook failed: " + t); }
            return;
        }

        // AOD
        if ("com.vivo.aod".equals(lpparam.packageName)) {
            com.neorbit.xposed.hooks.AodMusicCoverHook.hook(lpparam);
            return;
        }

        // Vivo Launcher
        if ("com.bbk.launcher2".equals(lpparam.packageName)) {
            com.neorbit.xposed.hooks.LauncherIslandHook.hook(lpparam);
            try { com.neorbit.xposed.hooks.GlassRealIconsHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": GlassRealIconsHook failed: " + t); }
            try { com.neorbit.xposed.hooks.StackSwipeHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": StackSwipeHook failed: " + t); }
            try { com.neorbit.xposed.hooks.GlassWidgetHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": GlassWidgetHook failed: " + t); }
            try { com.neorbit.xposed.hooks.LiveGlassHook.hook(lpparam); } catch (Throwable t) { XposedBridge.log(TAG + ": LiveGlassHook failed: " + t); }
        }
    }
}
