package com.neorbit.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Maps system notifications (downloads, timers, calls, taxi/delivery, OTP) to Dynamic Island. */
public class SuperXNotificationHook {

    private static final String TAG = "NeOrigin-SuperXNotification";

    private static final String CLASS_PLUGIN_NOTIFICATION_LISTENER =
            "com.vivo.systemuiplugin.systemui.statusbar.notification.PluginNotificationListenerImpl";
    private static final String CLASS_SUPERX_CAPSULE_CONTROLLER =
            "com.vivo.systemuiplugin.superx.statusbar.SuperXCapsuleDataController";

    private static volatile Context sContext = null;
    private static volatile ClassLoader sClassLoader = null;
    private static class CallRecord {
        final long startTime;
        volatile long lastSeen;
        CallRecord(long s, long l) { this.startTime = s; this.lastSeen = l; }
    }
    private static final Set<String> sActiveTrackers = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final java.util.Map<String, CallRecord> sCallRecords = new ConcurrentHashMap<>();
    private static volatile boolean sListenerHooked = false;
    private static volatile boolean sCapsuleControllerHooked = false;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        sClassLoader = lpparam.classLoader;
        FileDiag.log("Start", lpparam.packageName + " sdk=" + android.os.Build.VERSION.SDK_INT
                + " " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
                + " display=" + android.os.Build.DISPLAY + " listenerCls="
                + (XposedHelpers.findClassIfExists(CLASS_PLUGIN_NOTIFICATION_LISTENER, lpparam.classLoader) != null)
                + " capsuleCls=" + (XposedHelpers.findClassIfExists(CLASS_SUPERX_CAPSULE_CONTROLLER, lpparam.classLoader) != null));
        XposedBridge.log(TAG + ": Initializing SuperX Notification hooks in " + lpparam.packageName);

        try {
            Class<?> listenerCls = XposedHelpers.findClassIfExists(CLASS_PLUGIN_NOTIFICATION_LISTENER, lpparam.classLoader);
            if (listenerCls != null) {
                hookPluginNotificationListener(listenerCls);
            }
        } catch (Throwable t) {
            // Process doesn't link NotificationListenerController, safely ignored
        }

        try {
            Class<?> capsuleCls = XposedHelpers.findClassIfExists(CLASS_SUPERX_CAPSULE_CONTROLLER, lpparam.classLoader);
            if (capsuleCls != null) {
                hookSuperXCapsuleController(capsuleCls);
            }
        } catch (Throwable t) {
            // Safely ignored
        }

        try {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        String className = (String) param.args[0];
                        if (CLASS_PLUGIN_NOTIFICATION_LISTENER.equals(className)) {
                            Class<?> cls = (Class<?>) param.getResult();
                            if (cls != null) hookPluginNotificationListener(cls);
                        } else if (CLASS_SUPERX_CAPSULE_CONTROLLER.equals(className)) {
                            Class<?> cls = (Class<?>) param.getResult();
                            if (cls != null) hookSuperXCapsuleController(cls);
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking loadClass: " + t);
        }
    }

    private synchronized static void hookPluginNotificationListener(Class<?> cls) {
        if (sListenerHooked) return;
        sListenerHooked = true;
        sClassLoader = cls.getClassLoader();

        try {
            XposedBridge.hookAllMethods(cls, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.args != null && param.args.length > 0 && param.args[0] instanceof Context) {
                        sContext = (Context) param.args[0];
                    } else if (param.args != null && param.args.length > 1 && param.args[1] instanceof Context) {
                        sContext = (Context) param.args[1];
                    }
                }
            });

            XposedHelpers.findAndHookMethod(cls, "onNotificationPosted",
                    StatusBarNotification.class, NotificationListenerService.RankingMap.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                handleNotificationPosted(sbn);
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(cls, "onNotificationRemoved",
                    StatusBarNotification.class, NotificationListenerService.RankingMap.class, int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                String key = sbn.getKey();
                                String pkg = sbn.getPackageName();
                                CallRecord rec = sCallRecords.get(pkg);
                                if (rec != null) {
                                    rec.lastSeen = System.currentTimeMillis();
                                }
                                if (key != null) sCallBases.remove(key);
                                if (key != null && sActiveTrackers.remove(key)) {
                                    postIslandRemoval(key);
                                }
                            }
                        }
                    });

            FileDiag.log("Hooked", "notification listener");
            XposedBridge.log(TAG + ": Hooked PluginNotificationListenerImpl successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking PluginNotificationListenerImpl: " + t);
        }
    }

    private synchronized static void hookSuperXCapsuleController(Class<?> cls) {
        if (sCapsuleControllerHooked) return;
        sCapsuleControllerHooked = true;
        sClassLoader = cls.getClassLoader();

        try {
            XposedHelpers.findAndHookMethod(cls, "addAtomIslandElementToShow",
                    StatusBarNotification.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            StatusBarNotification sbn = (StatusBarNotification) param.args[0];
                            if (sbn != null) {
                                handleNotificationPosted(sbn);
                            }
                        }
                    });

            FileDiag.log("Hooked", "capsule controller");
            XposedBridge.log(TAG + ": Hooked SuperXCapsuleDataController successfully!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking SuperXCapsuleDataController: " + t);
        }
    }

    private static void handleNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null) return;
            Notification notif = sbn.getNotification();
            if (notif == null || notif.extras == null) return;

            String pkg = sbn.getPackageName();
            if (pkg == null || pkg.isEmpty()) return;
            if (updateDebugSwitch()) dumpAny(sbn, notif);
            if (isMessenger(pkg)) {
                FileDiag.log("Msg-posted", pkg + " ongoing=" + sbn.isOngoing()
                        + " media=" + isMediaNotification(sbn, notif)
                        + " vivoIsland=" + notif.extras.containsKey("notification.superx.island"));
            }


            if ("ru.dublgis.dgismobile".equals(pkg)) {
                FileDiag.log("Dgis-posted", "channel=" + notif.getChannelId() + " flags=" + notif.flags
                        + " vivoIsland=" + notif.extras.containsKey("notification.superx.island"));
            }

            // If genuine OriginOS island already exists, don't overwrite
            if (notif.extras.containsKey("notification.superx.island") &&
                !notif.extras.getBoolean("neorigin.synthetic.island", false)) {
                return;
            }

            // CRITICAL FIX: Skip any music or media playback notification!
            // OriginOS dynamic island already handles music natively via com.vivo.musicwidgetmix
            // (enhanced by MusicIslandHook). If SuperXNotificationHook also creates a synthetic
            // download/status island for a media notification, OriginOS enters STATE_DUAL_CAP
            // (dual capsule mode), displaying a tiny icon capsule + music capsule!
            // 2GIS navigation has a "Next" step button, which the media check would take for a player.
            if (!isDgisNavigation(pkg, notif) && isMediaNotification(sbn, notif)) {
                String key = sbn.getKey();
                if (key != null && sActiveTrackers.remove(key)) {
                    postIslandRemoval(key);
                }
                return;
            }

            Context ctx = getContext();
            Bundle config = ConfigReader.getConfig(ctx);

            boolean islandEnabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_ENABLED, true);
            if (!islandEnabled) return;

            Bundle extras = notif.extras;
            String key = sbn.getKey();

            if (handleFlashlight(ctx, config, notif, extras)) {
                return;
            }

            // Before the messenger branch: an incoming call is not "ongoing" and would be taken for a message.
            if (handleTelegramCall(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // Messengers go first: a message that says "таймер" must not turn into a timer.
            if (isMessenger(pkg) && !sbn.isOngoing()
                    && extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) == 0
                    && !extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)) {
                if (!handleSmsOtp(ctx, config, sbn, notif, extras, key)) {
                    handleMessage(ctx, config, sbn, notif, extras, key);
                }
                return;
            }

            // 1. Try Download Handler
            if (handleDownload(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 2. Try Timer / Stopwatch Handler
            if (handleTimer(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 3. Try VoIP / Call Handler
            if (handleCall(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // 4. Try Taxi & Delivery Handler
            boolean taxiHandled = handleTaxiDelivery(ctx, config, sbn, notif, extras, key);
            if ("ru.dublgis.dgismobile".equals(pkg) && FileDiag.enabled()) {
                FileDiag.dump("Dgis-result", "handled=" + taxiHandled + " isNav=" + isDgisNavigation(pkg, notif)
                        + " islandKey=" + extras.containsKey("notification.superx.island")
                        + " displays=" + extras.getInt("notification.superx.displays", -1)
                        + " template=" + extras.getInt("notification.superx.template", -1));
            }
            if (taxiHandled) {
                return;
            }

            // 5. Try SMS OTP Handler
            if (handleSmsOtp(ctx, config, sbn, notif, extras, key)) {
                return;
            }

            // If it was tracked previously and is no longer any of the above, request cleanup
            if (sActiveTrackers.remove(key)) {
                extras.putBoolean("neorigin.synthetic.island", true);
                extras.putInt("notification.superx.displays", 0);
                extras.putParcelable("notification.superx.island", new Bundle());
                postIslandRemoval(key);
            }

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Error handling notification: " + t);
            FileDiag.dump("Error", android.util.Log.getStackTraceString(t));
        } finally {
            try {
                if (!FileDiag.enabled()) return;
                Notification n = sbn.getNotification();
                FileDiag.dump("After", sbn.getPackageName() + " channel=" + n.getChannelId()
                        + " island=" + n.extras.containsKey("notification.superx.island")
                        + " synthetic=" + n.extras.getBoolean("neorigin.synthetic.island", false)
                        + " displays=" + n.extras.getInt("notification.superx.displays", -1)
                        + " template=" + n.extras.getInt("notification.superx.template", -1));
            } catch (Throwable ignored) {}
        }
    }

    /** Follows the "Записывать лог" setting; the first line after switching on says what this process hooked. */
    private static volatile boolean sDebugWas = false;

    private static boolean updateDebugSwitch() {
        try {
            boolean on = FileDiag.enabled();
            if (on && !sDebugWas) {
                FileDiag.dump("Debug-on", "sdk=" + android.os.Build.VERSION.SDK_INT + " " + android.os.Build.MANUFACTURER
                        + " " + android.os.Build.MODEL + " display=" + android.os.Build.DISPLAY
                        + " listenerHooked=" + sListenerHooked + " capsuleHooked=" + sCapsuleControllerHooked);
            }
            sDebugWas = on;
            return on;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Debug log: values only for navigation, taxi and delivery apps; everyone else keys only (no message text). */
    private static void dumpAny(StatusBarNotification sbn, Notification n) {
        String pkg = sbn.getPackageName();
        boolean open = "ru.dublgis.dgismobile".equals(pkg) || "ru.yandex.yandexmaps".equals(pkg)
                || "ru.yandex.yandexnavi".equals(pkg) || "com.google.android.apps.maps".equals(pkg)
                || "ru.yandex.taxi".equals(pkg) || "com.wildberries.taxi".equals(pkg)
                || "ru.fasten.taxi".equals(pkg) || "ru.yandex.eda".equals(pkg) || "ru.samokat".equals(pkg)
                || "com.instamart".equals(pkg) || "ru.deliveryclub".equals(pkg)
                || pkg.toLowerCase().contains("taxi") || pkg.toLowerCase().contains("uklon");
        if (open) { dumpDgis(sbn, n); return; }
        try {
            FileDiag.dump("Posted", pkg + " id=" + sbn.getId() + " channel=" + n.getChannelId()
                    + " category=" + n.category + " flags=" + n.flags + " ongoing=" + sbn.isOngoing()
                    + " actions=" + (n.actions == null ? 0 : n.actions.length)
                    + " vivoIsland=" + n.extras.containsKey("notification.superx.island")
                    + " extras=" + n.extras.keySet());
        } catch (Throwable t) {
            FileDiag.dump("Posted", pkg + " dump failed: " + t);
        }
    }

    /** Debug build: everything 2GIS puts into its notification (route text only, no other apps). */
    private static void dumpDgis(StatusBarNotification sbn, Notification n) {
        try {
            StringBuilder b = new StringBuilder();
            b.append("id=").append(sbn.getId()).append(" channel=").append(n.getChannelId())
                    .append(" flags=").append(n.flags).append(" category=").append(n.category)
                    .append(" ongoing=").append(sbn.isOngoing()).append(" group=").append(n.getGroup())
                    .append(" customView=").append(n.contentView != null).append("/").append(n.bigContentView != null)
                    .append(" largeIcon=").append(n.getLargeIcon() != null).append("\n");
            if (n.actions != null) {
                for (Notification.Action a : n.actions) {
                    b.append("  action: ").append(a == null ? null : a.title).append(" intent=")
                            .append(a != null && a.actionIntent != null).append("\n");
                }
            }
            for (String k : n.extras.keySet()) {
                Object v = n.extras.get(k);
                String vs;
                if (v instanceof Bundle) vs = "Bundle" + ((Bundle) v).keySet();
                else if (v instanceof CharSequence || v instanceof Number || v instanceof Boolean) vs = String.valueOf(v);
                else vs = v == null ? "null" : v.getClass().getSimpleName();
                b.append("  ").append(k).append(" = ").append(vs).append("\n");
            }
            FileDiag.dump("Posted-full", sbn.getPackageName() + " " + b);
        } catch (Throwable t) {
            FileDiag.dump("Dgis-posted", "dump failed: " + t);
        }
    }

    private static boolean isMediaNotification(StatusBarNotification sbn, Notification notif) {
        if (sbn == null || notif == null) return false;
        String pkg = sbn.getPackageName();
        if (pkg != null) {
            String lower = pkg.toLowerCase();
            if (lower.equals("com.vivo.musicwidgetmix") ||
                lower.contains("musicwidgetmix") ||
                lower.contains("spotify") ||
                lower.contains("soundcloud") ||
                lower.contains("deezer") ||
                lower.contains("tidal") ||
                lower.contains("poweramp") ||
                lower.contains("aimp") ||
                lower.contains("youtube.music") ||
                lower.contains("youtube") ||
                lower.contains("morphe") ||
                lower.contains("yandex.music") ||
                lower.contains("zvuk") ||
                lower.contains("apple.android.music") ||
                lower.contains("stellio") ||
                lower.contains("musicolet") ||
                lower.contains("retromusic") ||
                lower.contains("vimusic") ||
                lower.contains("blackhole") ||
                lower.contains("innertune") ||
                ConfigConstants.getDefaultPlayersSet().contains(pkg)) {
                return true;
            }

            Context ctx = getContext();
            if (ctx != null) {
                Bundle config = ConfigReader.getConfig(ctx);
                if (config != null) {
                    try {
                        String customStr = config.getString(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES);
                        if (customStr != null && !customStr.isEmpty()) {
                            for (String p : customStr.split("[,;\\s\\n\\r]+")) {
                                String clean = p.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
                                if (!clean.isEmpty() && (lower.equals(clean) || lower.contains(clean) || clean.contains(lower))) {
                                    return true;
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                    try {
                        ArrayList<String> enabledList = config.getStringArrayList(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES);
                        if (enabledList != null && enabledList.contains(pkg)) {
                            return true;
                        }
                    } catch (Throwable ignored) {}
                }
            }
        }

        // Category check
        if (Notification.CATEGORY_TRANSPORT.equals(notif.category)) {
            return true;
        }

        // Extras check for MediaSession and MediaStyle
        if (notif.extras != null) {
            if (notif.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                notif.extras.containsKey("android.mediaSession")) {
                return true;
            }
            String template = notif.extras.getString(Notification.EXTRA_TEMPLATE, "");
            if (template != null && template.contains("MediaStyle")) {
                return true;
            }
        }

        // Media playback actions check
        if (notif.actions != null && notif.actions.length > 0) {
            for (Notification.Action act : notif.actions) {
                if (act != null && act.title != null) {
                    String title = act.title.toString().toLowerCase();
                    if (title.contains("play") || title.contains("pause") ||
                        title.contains("next") || title.contains("prev") ||
                        title.contains("воспроиз") || title.contains("пауз") ||
                        title.contains("следующ") || title.contains("предыдущ")) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    // 1. DOWNLOAD HANDLER
    private static boolean handleDownload(Context ctx, Bundle config, StatusBarNotification sbn,
                                          Notification notif, Bundle extras, String key) {
        boolean downloadsEnabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
        if (!downloadsEnabled) return false;

        String pkg = sbn.getPackageName();
        if (isDgisNavigation(pkg, notif)) return false; // its route progress is not a download
        if (isDownloadBlacklisted(config, pkg)) {
            return false;
        }

        boolean allowAll = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true);
        if (!allowAll && !isDownloadPackageAllowed(config, pkg)) {
            return false;
        }

        int max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1);
        int progress = extras.getInt(Notification.EXTRA_PROGRESS, -1);
        boolean indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false);
        boolean hasProgress = (max > 0) || indeterminate;

        if (!hasProgress) return false;

        sActiveTrackers.add(key);

        int percent = 0;
        if (max > 0) {
            percent = Math.min(100, Math.max(0, (int) Math.round((progress * 100.0) / max)));
        }

        Icon leftIcon = resolveNotificationIcon(ctx, pkg, notif, extras);

        int progressColor = notif.color;
        if (progressColor == 0 || progressColor == Color.TRANSPARENT) {
            if ("com.android.vending".equals(pkg)) progressColor = Color.parseColor("#01875F");
            else if (pkg.contains("chrome")) progressColor = Color.parseColor("#1A73E8");
            else if (pkg.contains("firefox")) progressColor = Color.parseColor("#FF7139");
            else if (pkg.contains("yandex")) progressColor = Color.parseColor("#FF3333");
            else if (pkg.contains("opera")) progressColor = Color.parseColor("#FF1B2D");
            else if (pkg.contains("telegram")) progressColor = Color.parseColor("#24A1DE");
            else progressColor = Color.parseColor("#2979FF");
        }

        boolean paused = isDownloadPaused(notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", leftIcon);
        leftInfo.putInt("island.superx.leftInfo.generatingStatus", 0);

        Bundle rightInfo = new Bundle();
        rightInfo.putInt("island.superx.rightInfo.progressValue", percent);
        rightInfo.putString("island.superx.rightInfo.progressContent", indeterminate ? "..." : (percent + "%"));
        rightInfo.putInt("island.superx.rightInfo.progressColor", progressColor);
        rightInfo.putInt("island.superx.rightInfo.progressBgColor", Color.parseColor("#33FFFFFF"));
        rightInfo.putInt("island.superx.rightInfo.progressState", paused ? 2 : 1);

        if (notif.contentIntent != null) {
            rightInfo.putParcelable("island.superx.rightInfo.clickResp", notif.contentIntent);
        }

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 2);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putString("island.superx.business", "DOWNLOAD_PROGRESS");

        if (percent >= 100) {
            rightInfo.putInt("island.superx.rightCommonIconValue", 1);
            islandBundle.putBoolean("island.superx.permanent", false);
            islandBundle.putInt("island.superx.showTime", 3);
            sActiveTrackers.remove(key);
        } else {
            islandBundle.putBoolean("island.superx.permanent", true);
            islandBundle.putBoolean("island.superx.forceShow", true);
        }

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putString("notification.superx.scene", "DOWNLOAD");
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // 2. TIMER / STOPWATCH HANDLER
    private static boolean handleTimer(Context ctx, Bundle config, StatusBarNotification sbn,
                                       Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isClockPkg = "com.google.android.deskclock".equals(pkg) ||
                             "com.android.bbkclock".equals(pkg) ||
                             "com.sec.android.app.clockpackage".equals(pkg) ||
                             pkg.contains("clock") || pkg.contains("timer");

        boolean isAlarmCategory = Notification.CATEGORY_ALARM.equals(notif.category) ||
                                  Notification.CATEGORY_STOPWATCH.equals(notif.category);
        boolean hasChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false);

        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        String titleStr = title != null ? title.toString().toLowerCase() : "";
        String textStr = text != null ? text.toString().toLowerCase() : "";

        boolean isTimerWord = titleStr.contains("таймер") || titleStr.contains("timer") ||
                             titleStr.contains("секундомер") || titleStr.contains("stopwatch") ||
                             textStr.contains("таймер") || textStr.contains("timer");

        if (!isClockPkg && !isAlarmCategory && !hasChronometer && !isTimerWord) {
            return false;
        }

        String rawTime = text != null ? text.toString() : (title != null ? title.toString() : "00:00");
        Matcher m = Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?)").matcher(rawTime);
        String displayTime = m.find() ? m.group(1) : rawTime;
        if (displayTime.length() > 10) displayTime = displayTime.substring(0, 10);

        sActiveTrackers.add(key);

        Icon icon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", displayTime);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", "TIMER");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    /**
     * The torch island: a capsule, and a card with torch-strength buttons that opens on a tap.
     * The notification itself is posted by SystemEventsIslandHook (marked with EXTRA_FLASHLIGHT).
     */
    private static boolean handleFlashlight(Context ctx, Bundle config, Notification notif, Bundle extras) {
        if (!extras.getBoolean(SystemEventsIslandHook.EXTRA_FLASHLIGHT, false)) return false;
        if (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true)) return false;
        boolean ru = "ru".equals(java.util.Locale.getDefault().getLanguage());
        int step = SystemEventsIslandHook.torchStep(ctx);
        StringBuilder bars = new StringBuilder();
        for (int i = 0; i < SystemEventsIslandHook.TORCH_STEPS; i++) bars.append(i <= step ? '\u25CF' : '\u25CB').append(' ');
        Icon icon = SystemEventsIslandHook.createFlashlightIcon(0xFFFFCC00);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);
        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", com.neorbit.xposed.IslandLocale.getFlashlightIslandContent(ctx));
        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
        // No island clickResp: a tap expands the card with the buttons.
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", "VOIP_CALL");
        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putBoolean("neorigin.synthetic.island", true);

        ArrayList<String> labels = new ArrayList<>();
        ArrayList<PendingIntent> clicks = new ArrayList<>();
        labels.add("\u2212");
        clicks.add(broadcast(ctx, SystemEventsIslandHook.ACTION_FLASH_DOWN, 101));
        labels.add("+");
        clicks.add(broadcast(ctx, SystemEventsIslandHook.ACTION_FLASH_UP, 102));
        labels.add(ru ? "\u0412\u044b\u043a\u043b\u044e\u0447\u0438\u0442\u044c" : "Turn off");
        clicks.add(broadcast(ctx, SystemEventsIslandHook.ACTION_TOGGLE_FLASHLIGHT, 100));
        Bundle infos = buttonInfos(labels, clicks, -1);
        ArrayList<Integer> colors = new ArrayList<>();
        ArrayList<Integer> textColors = new ArrayList<>();
        colors.add(0xFF3A3A3C); textColors.add(Color.WHITE);
        colors.add(0xFF3A3A3C); textColors.add(Color.WHITE);
        colors.add(0xFFFFCC00); textColors.add(Color.BLACK);
        infos.putIntegerArrayList("notification.superx.infos.btnColorList", colors);
        infos.putIntegerArrayList("notification.superx.infos.btnTextColorList", textColors);

        Bundle base = new Bundle();
        base.putCharSequence("notification.superx.baseInfos.title", com.neorbit.xposed.IslandLocale.getFlashlightTitle(ctx));
        base.putCharSequence("notification.superx.baseInfos.content",
                (ru ? "\u042f\u0440\u043a\u043e\u0441\u0442\u044c " : "Strength ") + bars.toString().trim());
        base.putParcelable("notification.superx.baseInfos.icon", icon);
        extras.putBundle("notification.superx.baseInfos", base);
        extras.putBundle("notification.superx.infos", infos);
        extras.putString("notification.superx.scene", "VOIP_CALL");
        extras.putInt("notification.superx.template", 8);
        extras.putInt("notification.superx.operation", 1);
        extras.putBoolean("notification.superx.showNotify", true);
        extras.putString("SUPERX_VALUE", "true");
        if (notif.contentIntent != null) extras.putParcelable("notification.superx.clickResp", notif.contentIntent);
        extras.putInt("notification.superx.displays", 256 | 16 | 1);
        return true;
    }

    private static PendingIntent broadcast(Context ctx, String action, int code) {
        return PendingIntent.getBroadcast(ctx, code, new Intent(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // key -> start of the talk on the elapsedRealtime clock; a re-post must not restart the timer
    private static final Map<String, Long> sCallBases = new ConcurrentHashMap<>();

    /** Incoming and ongoing calls of Telegram and its forks (AyuGram, exteraGram). */
    private static boolean handleTelegramCall(Context ctx, Bundle config, StatusBarNotification sbn,
                                              Notification notif, Bundle extras, String key) {
        if (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true)) return false;
        String pkg = sbn.getPackageName();
        if (!isMessenger(pkg) || pkg.startsWith("com.whatsapp")) return false;
        if (notif.actions == null || notif.actions.length == 0) return false;
        // Incoming: a CallStyle notification. Ongoing: no category, only Telegram's fixed id 201.
        boolean incoming = Notification.CATEGORY_CALL.equals(notif.category)
                && extras.getInt("android.callType") == 1;
        if (!incoming && !(sbn.getId() == 201 && sbn.isOngoing())) return false;
        // Incoming has the name in the title, ongoing in the text under "Ongoing Telegram call".
        CharSequence name = extras.getCharSequence(incoming ? Notification.EXTRA_TITLE : Notification.EXTRA_TEXT);
        if (name == null || name.length() == 0) return false;

        Icon avatar = null;
        Object person = extras.get("android.callPerson");
        if (person instanceof Person) avatar = ((Person) person).getIcon();
        if (avatar == null) avatar = resolveNotificationIcon(ctx, pkg, notif, extras);

        CharSequence status; // right side of the capsule
        CharSequence detail; // second line of the card
        if (incoming) {
            status = name.length() > 22 ? name.subSequence(0, 20) + "…" : name;
            detail = extras.getCharSequence(Notification.EXTRA_TEXT, "");
        } else {
            Long base = sCallBases.get(key);
            if (base == null) {
                long age = notif.when > 0 ? Math.max(0, System.currentTimeMillis() - notif.when) : 0;
                base = android.os.SystemClock.elapsedRealtime() - age;
                sCallBases.put(key, base);
            }
            // Vivo's island text views tick by themselves when given this JSON (their TimerFormat).
            status = detail = "{\"base\":" + base + ",\"elapsedFormatMS\":\"%02d:%02d\",\"started\":true}";
        }
        sActiveTrackers.add(key);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", avatar);
        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", status);
        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
        // No island clickResp: a tap expands the card with the buttons.
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", "VOIP_CALL");
        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putBoolean("neorigin.synthetic.island", true);

        // The app's own buttons: decline and answer, or hang up. Answer is green, the rest red.
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<PendingIntent> clicks = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();
        Object answer = extras.get("android.answerIntent");
        for (Notification.Action action : notif.actions) {
            if (action == null || action.actionIntent == null || action.title == null) continue;
            labels.add(action.title.toString());
            clicks.add(action.actionIntent);
            colors.add(action.actionIntent.equals(answer) ? 0xFF2EB85C : 0xFFE53935);
        }
        Bundle base = new Bundle();
        base.putCharSequence("notification.superx.baseInfos.title", name);
        base.putCharSequence("notification.superx.baseInfos.content", detail);
        base.putParcelable("notification.superx.baseInfos.icon", avatar);
        Bundle infos = buttonInfos(labels, clicks, -1);
        infos.putIntegerArrayList("notification.superx.infos.btnColorList", colors);
        extras.putBundle("notification.superx.baseInfos", base);
        extras.putBundle("notification.superx.infos", infos);
        extras.putString("notification.superx.scene", "VOIP_CALL");
        extras.putInt("notification.superx.template", 8);
        extras.putInt("notification.superx.operation", 1);
        extras.putBoolean("notification.superx.showNotify", true);
        extras.putString("SUPERX_VALUE", "true");
        if (notif.contentIntent != null) {
            extras.putParcelable("notification.superx.clickResp", notif.contentIntent);
        }
        extras.putInt("notification.superx.displays", 256 | 16 | 1);
        FileDiag.log("Call-island", (incoming ? "incoming, " : "ongoing, ") + pkg + ", buttons=" + labels.size());
        return true;
    }

    // 3. VOIP / CALL HANDLER
    private static boolean handleCall(Context ctx, Bundle config, StatusBarNotification sbn,
                                      Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isCallCat = Notification.CATEGORY_CALL.equals(notif.category);
        boolean isCallApp = "org.telegram.messenger".equals(pkg) ||
                            "com.whatsapp".equals(pkg) ||
                            "com.discord".equals(pkg) ||
                            "com.viber.voip".equals(pkg) ||
                            "com.google.android.dialer".equals(pkg) ||
                            "com.android.incallui".equals(pkg) ||
                            "com.android.server.telecom".equals(pkg);

        if (!isCallCat && !isCallApp) return false;
        if (!sbn.isOngoing()) return false;

        sActiveTrackers.add(key);

        // Retain call start timestamp across Telegram app switches
        String callKey = pkg;
        long now = System.currentTimeMillis();
        CallRecord rec = sCallRecords.get(callKey);
        long callStart;
        if (rec != null && (now - rec.lastSeen) < 180_000L && (now - rec.startTime) < 12 * 3600 * 1000L) {
            callStart = rec.startTime;
            rec.lastSeen = now;
        } else {
            callStart = notif.when > 0 ? notif.when : now;
            sCallRecords.put(callKey, new CallRecord(callStart, now));
        }
        notif.when = callStart;
        extras.putLong(Notification.EXTRA_SHOW_WHEN, callStart);

        Icon callerIcon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", callerIcon);

        Bundle rightInfo = new Bundle();
        ArrayList<Integer> waveColors = new ArrayList<>();
        waveColors.add(Color.parseColor("#00E676"));
        waveColors.add(Color.parseColor("#00B0FF"));
        rightInfo.putIntegerArrayList("island.superx.rightInfo.waveColor", waveColors);
        rightInfo.putInt("island.superx.rightInfo.waveState", 1);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 5); // Pulsing wave visualizer
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", true);
        islandBundle.putString("island.superx.business", "VOIP_CALL");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // "car, plate" or "car plate" with a CIS plate; unknown formats stay on the car line.
    // In the formats: L = capital letter, _ = optional space or hyphen.
    private static final Pattern CAR_PLATE = Pattern.compile(("(.+?)(?:, | (?=(?:"
            + "\\d\\d_L_\\d{3}_LL"            // Uzbekistan, private
            + "|\\d\\d_\\d{3}_LLL"            // Uzbekistan, company; Kyrgyzstan, old
            + "|\\d\\d_KG_\\d{3}_LLL"         // Kyrgyzstan
            + "|L_\\d{3}_LL_\\d{2,3}"         // Russia
            + "|LL_\\d{3}_\\d{2,3}"           // Russia, taxi
            + "|\\d{3}_LL{1,2}_\\d\\d"        // Kazakhstan
            + "|\\d{4}_LL_\\d{1,2}"           // Belarus, Tajikistan
            + "|\\d\\d_LL_\\d{3}"             // Armenia, Azerbaijan
            + "|LL_\\d{3,4}_LL"               // Georgia, Ukraine, Turkmenistan
            + "|LLL_\\d{3}"                   // Moldova
            + ")$))(.+)").replace("_", "[ -]?").replace("L", "\\p{Lu}"));

    // 4. NAVIGATION, TAXI & DELIVERY HANDLER
    private static boolean handleTaxiDelivery(Context ctx, Bundle config, StatusBarNotification sbn,
                                              Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isTaxi = "ru.yandex.taxi".equals(pkg) || "com.ubercab".equals(pkg) ||
                         "com.didi.global".equals(pkg) || "ru.citymobile.citystar".equals(pkg) ||
                         "uz.wildberries.taxi.client".equals(pkg) || "ua.com.uklontaxi".equals(pkg) ||
                         "com.fasten.rider".equals(pkg) || "ru.yandex.uber".equals(pkg); // Fasten, Fasten Russia

        // Fasten and WB Taxi post the live ride as an ongoing notification; their alerts would make a second capsule.
        boolean isRideCard = "com.fasten.rider".equals(pkg) || "ru.yandex.uber".equals(pkg) ||
                             "uz.wildberries.taxi.client".equals(pkg);
        if (isRideCard && (notif.flags & Notification.FLAG_ONGOING_EVENT) == 0) return false;

        // Only the active navigation foreground notification becomes an island.
        boolean isYandexNavigation = "ru.yandex.yandexmaps".equals(pkg) &&
                "navigation".equals(notif.category) &&
                (notif.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        boolean isDgis = isDgisNavigation(pkg, notif);
        // Google Maps: ongoing "navigation" notification, title = distance to the turn, text = maneuver,
        // subText = "time · distance · arrival", large icon = the maneuver picture. No custom views.
        boolean isGoogleMaps = "com.google.android.apps.maps".equals(pkg) &&
                "navigation".equals(notif.category) &&
                (notif.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        boolean isMapsNavigation = isYandexNavigation || isDgis || isGoogleMaps;

        boolean isDelivery = "ru.yandex.eda".equals(pkg) || "ru.samokat".equals(pkg) ||
                             "com.instamart".equals(pkg) || "ru.deliveryclub".equals(pkg) ||
                             "ru.cdek.client".equals(pkg) || "ru.ozon.app.android".equals(pkg) ||
                             "uz.uzum.tezkor".equals(pkg);

        if (!isTaxi && !isDelivery && !isMapsNavigation) return false;

        // 2GIS turn-by-turn guidance (walking, car) draws its own view instead of title and text.
        if (isDgis && extras.getBoolean("android.contains.customView")) {
            return showDgisTurnByTurn(ctx, notif, extras, key);
        }

        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text == null || text.length() == 0) {
            text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        }
        if (title == null || title.length() == 0) {
            title = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
        }
        if (title == null && text == null) return false;

        // 2GIS posts the step as title and "distance or stops · time · …" as text, plus a direction line
        // on transit steps. Lay it out like Yandex: the number is the headline, the step goes under it.
        String dgisRest = "";
        if (isDgis && title != null) {
            String step = title.toString().replace('\n', ' ');
            title = step;
            String[] lines = text == null ? new String[]{""} : text.toString().split("\n", 2);
            String[] parts = lines[0].split(" · ", 2);
            if (parts.length > 1) {
                title = parts[0];
                text = step;
                // The direction matters more than the trailing "1 маршрут".
                dgisRest = lines.length > 1 ? parts[1].split(" · ")[0] + " · " + lines[1] : parts[1];
            }
        }

        CharSequence instruction = text != null && text.length() > 0 ? text : title;
        CharSequence display = (isMapsNavigation || isRideCard) && title != null && title.length() > 0
                ? title : instruction;
        String status = display.toString();
        // The icon already shows the mode ("пешком 500 м" -> "500 м"); keeps the compact island narrow.
        if (isMapsNavigation) {
            status = status.replaceFirst("(?iu)^\\s*(пешком|на машине|на автомобиле|на транспорте|транспорт|на велосипеде|на самокате|walk(ing)?|drive|driving|transit|cycling)\\s+(?=\\S)", "");
        }
        if (status.length() > 22) status = status.substring(0, 20) + "…";

        sActiveTrackers.add(key);

        // 2GIS draws the current step in its own large icon.
        Icon icon = isYandexNavigation ? NavigationArrowIcon.forInstruction(instruction)
                : resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", status);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        islandBundle.putBoolean("island.superx.permanent", true);
        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putBoolean("neorigin.synthetic.island", true);

        if (isMapsNavigation || isRideCard) {
            // Native OriginOS navigation card (template 9, DrivingNaviSuperXTemplate), same keys as Amap.
            // Only data the app really posts: distance (title), maneuver/street (text) and the ETA, from
            // Yandex's own expanded view or the rest of the 2GIS text.
            // Template 9 has no progress bar, so the ETA goes in dirSubText.
            Bundle infos = new Bundle();
            infos.putParcelable("notification.superx.infos.dirIcon", icon);
            infos.putString("notification.superx.infos.mainHighlightText", title == null ? "" : title.toString());
            infos.putString("notification.superx.infos.mainNormalText",
                    instruction == title || instruction == null ? "" : instruction.toString());
            Object[] live = viewValues(ctx, "ru.yandex.yandexmaps", notif.bigContentView, "remainingDistanceView",
                    "remainingTimeView", "timeOfArrivalView", "traffic_light_data", "traffic_light_view");
            CharSequence googleEta = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
            String eta = isDgis ? dgisRest : isGoogleMaps ? (googleEta == null ? "" : googleEta.toString())
                    : joinTexts(live, 0, 3);
            if (!eta.isEmpty()) infos.putString("notification.superx.infos.dirSubText", eta);
            // Traffic light countdown, only while Yandex shows its own traffic light block.
            String light = joinTexts(live, 3, 4);
            if (!light.isEmpty() && !Integer.valueOf(android.view.View.GONE).equals(live[4])) {
                infos.putInt("notification.superx.infos.dirAssistType", 1); // 1 = text in the right block
                infos.putString("notification.superx.infos.dirAssistText", "🚦 " + light);
            }
            if (isRideCard && text != null) {
                // The plate gets its own line.
                Matcher car = CAR_PLATE.matcher(text.toString());
                if (car.matches()) {
                    infos.putString("notification.superx.infos.mainNormalText", car.group(1));
                    infos.putString("notification.superx.infos.dirSubText", car.group(2));
                }
            }
            extras.putParcelable("notification.superx.infos", infos);
            extras.putString("notification.superx.scene", "NAVIGATION");
            extras.putInt("notification.superx.template", 9);
            extras.putInt("notification.superx.operation", 1);
            extras.putBoolean("notification.superx.showNotify", true);
            extras.putString("SUPERX_VALUE", "true");
            if (notif.contentIntent != null) {
                extras.putParcelable("notification.superx.clickResp", notif.contentIntent);
            }
            // No island clickResp: a tap expands the system card, as for Amap.
            extras.putInt("notification.superx.displays", 256 | 16 | 1);
            if (isRideCard) {
                // Ride card: the big card (template 8) with no buttons, because its text may take two lines
                // (the plain card cuts it to one); a car picture on the right.
                String car = infos.getString("notification.superx.infos.mainNormalText", "");
                String plate = infos.getString("notification.superx.infos.dirSubText");
                Bundle base = new Bundle();
                base.putCharSequence("notification.superx.baseInfos.title", title == null ? "" : title);
                base.putCharSequence("notification.superx.baseInfos.content",
                        plate == null ? car : car + "\n" + plate);
                base.putParcelable("notification.superx.baseInfos.icon", icon);
                base.putInt("notification.superx.baseInfos.subInfo", 3); // 3 = picture beside the title
                base.putParcelable("notification.superx.baseInfos.subImage", carPicture(car));
                extras.putBundle("notification.superx.baseInfos", base);
                extras.putBundle("notification.superx.infos",
                        buttonInfos(new ArrayList<>(), new ArrayList<>(), 0));
                extras.putInt("notification.superx.template", 8);
            }
            if (isDgis) {
                String[] rest = dgisRest.split(" · ", 2);
                String head = String.valueOf(title);
                String step = instruction == title || instruction == null ? "" : instruction.toString();
                dgisButtonsCard(extras, notif, rest[0].isEmpty() ? head : head + " · " + rest[0],
                        rest.length > 1 ? step + " · " + rest[1] : step, icon);
                // 2GIS marks its only notification as a group summary, which Yandex Maps does not.
                notif.flags &= ~Notification.FLAG_GROUP_SUMMARY;
                FileDiag.log("Dgis-island", "island data added");
            }
            return true;
        }

        if (notif.contentIntent != null) islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putString("island.superx.business", isTaxi ? "BUSINESS_TAXI" : "BUSINESS_EXPRESS");
        extras.putInt("notification.superx.displays", 256 | 16);
        return true;
    }

    private static boolean showDgisTurnByTurn(Context ctx, Notification notif, Bundle extras, String key) {
        // The visible line, e.g. "10 мин · 800 м · Анхор".
        Object line = viewValues(ctx, "ru.dublgis.dgismobile", notif.bigContentView, "notification_text")[0];
        if (!(line instanceof String) || ((String) line).isEmpty()) return false;
        String[] parts = ((String) line).split(" · ", 3);
        // The notification text is "40 м\nplace": the distance (or street) of the next maneuver comes first.
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        String next = text == null ? "" : text.toString().split("\n", 2)[0];
        if (next.isEmpty()) next = parts.length > 1 ? parts[1] : parts[0];
        sActiveTrackers.add(key);
        // 2GIS draws the next maneuver in the large icon.
        Icon maneuver = resolveNotificationIcon(ctx, "ru.dublgis.dgismobile", notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", maneuver);
        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", next);
        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
        islandBundle.putBoolean("island.superx.permanent", true);

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putBoolean("neorigin.synthetic.island", true);
        dgisButtonsCard(extras, notif, next, line.toString(), maneuver);
        extras.putString("notification.superx.scene", "NAVIGATION");
        extras.putInt("notification.superx.operation", 1);
        extras.putBoolean("notification.superx.showNotify", true);
        extras.putString("SUPERX_VALUE", "true");
        if (notif.contentIntent != null) {
            extras.putParcelable("notification.superx.clickResp", notif.contentIntent);
        }
        extras.putInt("notification.superx.displays", 256 | 16 | 1);
        notif.flags &= ~Notification.FLAG_GROUP_SUMMARY;
        return true;
    }

    /** A side view of a car, painted in the colour the ride text names; light grey if it names none. */
    private static Icon carPicture(String car) {
        String name = car.toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
        String[] words = {"бел", "черн", "сер", "красн", "син", "голуб", "зелен", "желт", "оранж", "корич", "беж", "фиолет"};
        int[] colors = {0xFFFFFFFF, 0xFF1C1C1E, 0xFF9E9E9E, 0xFFE53935, 0xFF1E5BD6, 0xFF4FC3F7,
                0xFF2E9E4F, 0xFFFFD21E, 0xFFFB8C00, 0xFF795548, 0xFFD7C4A3, 0xFF8E44AD};
        int color = 0xFFCFD3D8;
        for (int i = 0; i < words.length; i++) {
            if (name.startsWith(words[i])) {
                color = colors[i];
                break;
            }
        }

        Bitmap bitmap = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        android.graphics.Path body = new android.graphics.Path();
        body.moveTo(6, 100);
        body.lineTo(6, 78);
        body.quadTo(8, 68, 24, 66);
        body.lineTo(46, 44);
        body.quadTo(50, 40, 58, 40);
        body.lineTo(94, 40);
        body.quadTo(102, 40, 108, 48);
        body.lineTo(122, 66);
        body.quadTo(138, 70, 138, 82);
        body.lineTo(138, 100);
        body.close();
        paint.setColor(color);
        canvas.drawPath(body, paint);
        // A light outline keeps a black car visible on the black island.
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(0xFF8A8F96);
        canvas.drawPath(body, paint);
        paint.setStyle(android.graphics.Paint.Style.FILL);
        paint.setColor(0xFF33414F); // windows
        android.graphics.Path windows = new android.graphics.Path();
        windows.moveTo(36, 66);
        windows.lineTo(54, 47);
        windows.lineTo(97, 47);
        windows.lineTo(111, 66);
        windows.close();
        canvas.drawPath(windows, paint);
        paint.setColor(color);
        canvas.drawRect(72, 47, 77, 66, paint); // door pillar
        for (int x : new int[]{38, 106}) {
            paint.setColor(0xFF101012);
            canvas.drawCircle(x, 100, 16, paint);
            paint.setColor(0xFFB0B4BA);
            canvas.drawCircle(x, 100, 7, paint);
        }
        return Icon.createWithBitmap(bitmap);
    }

    /** One card for every 2GIS route: buttons card (template 8) with the app's own actions. */
    private static void dgisButtonsCard(Bundle extras, Notification notif, CharSequence title,
                                        CharSequence content, Icon icon) {
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<PendingIntent> clicks = new ArrayList<>();
        if (notif.actions != null) {
            for (Notification.Action action : notif.actions) {
                if (action == null || action.actionIntent == null || action.title == null) continue;
                labels.add(action.title.toString());
                clicks.add(action.actionIntent);
            }
        }
        if (labels.isEmpty()) return;
        Bundle base = new Bundle();
        base.putCharSequence("notification.superx.baseInfos.title", title);
        base.putCharSequence("notification.superx.baseInfos.content", content);
        base.putParcelable("notification.superx.baseInfos.icon", icon);
        extras.putBundle("notification.superx.baseInfos", base);
        extras.putBundle("notification.superx.infos", buttonInfos(labels, clicks, labels.size() - 1));
        extras.putInt("notification.superx.template", 8);
    }

    /** 2GIS route guidance; it has no category, only its own channel (a second one for alerts). */
    static boolean isDgisNavigation(String pkg, Notification notif) {
        String channel = notif.getChannelId();
        return "ru.dublgis.dgismobile".equals(pkg) &&
                (notif.flags & Notification.FLAG_ONGOING_EVENT) != 0 &&
                ("appBackgroundNavigationChannel".equals(channel) ||
                 "appBackgroundNavigationChannelPopup".equals(channel));
    }

    // 5. SMS OTP CODE HANDLER
    private static boolean handleSmsOtp(Context ctx, Bundle config, StatusBarNotification sbn,
                                        Notification notif, Bundle extras, String key) {
        boolean enabled = config == null || config.getBoolean(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true);
        if (!enabled) return false;

        String pkg = sbn.getPackageName();
        boolean isSms = "com.google.android.apps.messaging".equals(pkg) ||
                        "com.android.mms".equals(pkg) ||
                        "com.samsung.android.messaging".equals(pkg) ||
                        pkg.contains("mms") || pkg.contains("sms") || pkg.contains("message");

        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        String combined = ((title != null ? title : "") + " " + (text != null ? text : "")).toLowerCase();

        boolean hasKeyword = combined.contains("код") || combined.contains("code") ||
                             combined.contains("пароль") || combined.contains("password") ||
                             combined.contains("auth") || combined.contains("подтвержд") ||
                             combined.contains("otp") || combined.contains("mã") ||
                             combined.contains("xác thực") || combined.contains("xác nhận");

        if (!hasKeyword && !isSms) return false;
        if (!hasKeyword) return false;

        String rawContent = (title != null ? title : "") + " " + (text != null ? text : "");
        Matcher m = Pattern.compile("(?<!\\d)(\\d{4,8})(?!\\d)").matcher(rawContent);
        if (!m.find()) return false;
        String code = m.group(1);

        Icon icon = resolveNotificationIcon(ctx, pkg, notif, extras);

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", icon);

        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", com.neorbit.xposed.IslandLocale.getOtpIslandContent(ctx, code));

        PendingIntent copyPi = SystemEventsIslandHook.createClipboardCopyIntent(ctx, code);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);

        if (copyPi != null) {
            islandBundle.putParcelable("island.superx.clickResp", copyPi);
        } else if (notif.contentIntent != null) {
            islandBundle.putParcelable("island.superx.clickResp", notif.contentIntent);
        }
        islandBundle.putInt("island.superx.islandClick", 1);
        islandBundle.putBoolean("island.superx.permanent", false);
        islandBundle.putInt("island.superx.showTime", 7); // 7s timeout
        islandBundle.putString("island.superx.business", "SMS_OTP");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putInt("notification.superx.displays", 256 | 16);
        extras.putBoolean("neorigin.synthetic.island", true);
        return true;
    }

    // 6. MESSENGER HANDLER (Telegram, WhatsApp)
    private static final Map<String, long[]> sShownMessages = new ConcurrentHashMap<>(); // key -> {message time, first shown}

    private static boolean isMessenger(String pkg) {
        return "org.telegram.messenger".equals(pkg) || "org.telegram.messenger.web".equals(pkg)
                || "com.radolyn.ayugram".equals(pkg) || "com.exteragram.messenger".equals(pkg)
                || "com.whatsapp".equals(pkg) || "com.whatsapp.w4b".equals(pkg);
    }

    private static void handleMessage(Context ctx, Bundle config, StatusBarNotification sbn,
                                      Notification notif, Bundle extras, String key) {
        if (ctx == null || (config != null && !config.getBoolean(ConfigConstants.KEY_ISLAND_MESSAGES_ENABLED, true))) return;
        FileDiag.log("Msg-seen", sbn.getPackageName());
        if ((notif.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        // Message text must not appear on a locked phone.
        KeyguardManager keyguard = ctx.getSystemService(KeyguardManager.class);
        if (keyguard == null || keyguard.isKeyguardLocked()) {
            FileDiag.log("Msg-skip", "phone locked");
            return;
        }

        // Only what the messenger itself posted: the last MessagingStyle entry.
        Parcelable[] messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (messages == null || messages.length == 0 || !(messages[messages.length - 1] instanceof Bundle)) {
            FileDiag.log("Msg-skip", "notification has no message list");
            return;
        }
        Bundle last = (Bundle) messages[messages.length - 1];
        CharSequence text = last.getCharSequence("text");
        CharSequence sender = last.getCharSequence("sender");
        Object person = last.get("sender_person");
        if (person instanceof Person) sender = ((Person) person).getName();
        // No sender means the user's own message (e.g. the update after a reply).
        if (text == null || text.length() == 0 || sender == null || sender.length() == 0) {
            FileDiag.log("Msg-skip", "no sender or text (own message?)");
            return;
        }

        // The same notification arrives from two hooks and is re-posted on updates:
        // keep showing it for 8 s, then ignore re-posts of the same message.
        long time = last.getLong("time");
        long now = System.currentTimeMillis();
        long[] shown = sShownMessages.get(key);
        if (shown == null || shown[0] != time) sShownMessages.put(key, new long[]{time, now});
        else if (now - shown[1] > 8000) return;
        sActiveTrackers.add(key);

        String line = sender + ": " + text.toString().replace('\n', ' ');
        if (line.length() > 22) line = line.substring(0, 20) + "…";

        Bundle leftInfo = new Bundle();
        leftInfo.putParcelable("island.superx.leftInfo.icon", resolveNotificationIcon(ctx, sbn.getPackageName(), notif, extras));
        Bundle rightInfo = new Bundle();
        rightInfo.putCharSequence("island.superx.rightInfo.content", line);

        Bundle islandBundle = new Bundle();
        islandBundle.putInt("island.superx.leftTemplate", 101);
        islandBundle.putInt("island.superx.rightTemplate", 102);
        islandBundle.putParcelable("island.superx.leftInfo", leftInfo);
        islandBundle.putParcelable("island.superx.rightInfo", rightInfo);
        // No island clickResp: a tap expands the card with the two buttons, as for navigation.
        islandBundle.putBoolean("island.superx.permanent", false);
        islandBundle.putInt("island.superx.showTime", 8);
        islandBundle.putString("island.superx.business", "MESSAGE");

        extras.putParcelable("notification.superx.island", islandBundle);
        extras.putBoolean("neorigin.synthetic.island", true);

        ArrayList<String> labels = new ArrayList<>();
        ArrayList<PendingIntent> clicks = new ArrayList<>();
        PendingIntent reply = replyWindowIntent(ctx, key, notif, sender, text,
                resolveNotificationIcon(ctx, sbn.getPackageName(), notif, extras));
        PendingIntent read = markReadIntent(notif);
        boolean russian = "ru".equals(ctx.getResources().getConfiguration().getLocales().get(0).getLanguage());
        if (reply != null) {
            labels.add(russian ? "Ответить" : "Reply");
            clicks.add(reply);
        }
        if (read != null) {
            labels.add(russian ? "Прочитано" : "Mark as read");
            clicks.add(read);
        }
        if (labels.isEmpty()) {
            extras.putInt("notification.superx.displays", 256 | 16);
        } else {
            // OriginOS card with buttons (template 8, ButtonsSuperXTemplate).
            Bundle base = new Bundle();
            base.putCharSequence("notification.superx.baseInfos.title", sender);
            base.putCharSequence("notification.superx.baseInfos.content", text);
            base.putParcelable("notification.superx.baseInfos.icon",
                    resolveNotificationIcon(ctx, sbn.getPackageName(), notif, extras));
            Bundle infos = buttonInfos(labels, clicks, 0);
            extras.putBundle("notification.superx.baseInfos", base);
            extras.putBundle("notification.superx.infos", infos);
            extras.putString("notification.superx.scene", "MESSAGE");
            extras.putInt("notification.superx.template", 8);
            extras.putInt("notification.superx.operation", 1);
            extras.putBoolean("notification.superx.showNotify", true);
            extras.putString("SUPERX_VALUE", "true");
            if (notif.contentIntent != null) {
                extras.putParcelable("notification.superx.clickResp", notif.contentIntent);
            }
            extras.putInt("notification.superx.displays", 256 | 16 | 1);
        }
        FileDiag.log("Msg-buttons", "reply=" + (reply != null) + " read=" + (read != null));
        FileDiag.log("Msg-island", "island data added, " + sbn.getPackageName());
    }

    /** Rounded text buttons of template 8; the one at index primary is blue. */
    private static Bundle buttonInfos(ArrayList<String> labels, ArrayList<PendingIntent> clicks, int primary) {
        ArrayList<Integer> background = new ArrayList<>();
        ArrayList<Integer> foreground = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            background.add(i == primary ? 0xFF24A1DE : 0xFF3A3A3C);
            foreground.add(Color.WHITE);
        }
        Bundle infos = new Bundle();
        infos.putInt("notification.superx.infos.btnType", 1); // 1 = rounded text buttons
        infos.putStringArrayList("notification.superx.infos.btnTextList", labels);
        infos.putIntegerArrayList("notification.superx.infos.btnTextColorList", foreground);
        infos.putIntegerArrayList("notification.superx.infos.btnColorList", background);
        infos.putParcelableArrayList("notification.superx.infos.btnClickRespList", clicks);
        return infos;
    }

    private static ArrayList<Notification.Action> allActions(Notification notif) {
        ArrayList<Notification.Action> actions = new ArrayList<>();
        if (notif.actions != null) Collections.addAll(actions, notif.actions);
        actions.addAll(new Notification.WearableExtender(notif).getActions()); // Telegram may put them only here
        return actions;
    }

    /** The messenger's own "mark as read", or null if it offers none. */
    @SuppressWarnings("deprecation")
    private static PendingIntent markReadIntent(Notification notif) {
        for (Notification.Action action : allActions(notif)) {
            if (action == null || action.actionIntent == null || action.getRemoteInputs() != null) continue;
            String title = String.valueOf(action.title).toLowerCase(java.util.Locale.ROOT);
            FileDiag.log("Msg-action-" + title, "semantic=" + action.getSemanticAction(), 1);
            if (action.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ
                    || title.contains("прочит") || title.contains("read")) {
                return action.actionIntent;
            }
        }
        Notification.CarExtender.UnreadConversation car = new Notification.CarExtender(notif).getUnreadConversation();
        return car == null ? null : car.getReadPendingIntent();
    }

    /** Opens our reply window; null if the notification has no free-text reply action. */
    private static PendingIntent replyWindowIntent(Context ctx, String key, Notification notif,
                                                   CharSequence sender, CharSequence text, Icon avatar) {
        for (Notification.Action action : allActions(notif)) {
            if (action == null || action.actionIntent == null || action.getRemoteInputs() == null) continue;
            for (RemoteInput input : action.getRemoteInputs()) {
                if (!input.getAllowFreeFormInput()) continue;
                Intent intent = new Intent()
                        .setClassName("com.neorbit", "com.neorbit.ui.ReplyActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra("sender", sender)
                        .putExtra("text", text)
                        .putExtra("reply", action.actionIntent)
                        .putExtra("input", input)
                        .putExtra("avatar", avatar)
                        .putExtra("open", notif.contentIntent);
                return PendingIntent.getActivity(ctx, key.hashCode(), intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            }
        }
        return null;
    }

    // HELPER METHODS

    /**
     * Values an app (pkg) set on views of its own notification, by view id name: a TextView's text,
     * or the visibility Integer of a view; null where it set nothing.
     */
    private static Object[] viewValues(Context ctx, String pkg, android.widget.RemoteViews views, String... names) {
        Object[] values = new Object[names.length];
        if (ctx == null || views == null) return values;
        try {
            android.content.res.Resources res = ctx.getPackageManager()
                    .getResourcesForApplication(pkg);
            int[] ids = new int[names.length];
            for (int i = 0; i < names.length; i++) {
                ids[i] = res.getIdentifier(names[i], "id", pkg);
            }
            Object actions = XposedHelpers.getObjectField(views, "mActions");
            if (actions == null) {
                Object portrait = XposedHelpers.getObjectField(views, "mPortrait");
                if (portrait != null) actions = XposedHelpers.getObjectField(portrait, "mActions");
            }
            if (!(actions instanceof java.util.List)) return values;
            for (Object action : (java.util.List<?>) actions) {
                Object id = field(action, "mViewId", "viewId");
                if (!(id instanceof Integer)) continue;
                Object value = field(action, "mValue", "value");
                for (int i = 0; i < ids.length; i++) {
                    if (ids[i] == 0 || (Integer) id != ids[i]) continue;
                    if (value instanceof CharSequence) values[i] = value.toString().trim();
                    else if ("setVisibility".equals(field(action, "mMethodName", "methodName"))) values[i] = value;
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": notification view read failed: " + t);
        }
        return values;
    }

    /** Non-empty texts of values[from..to), joined with " · ". */
    private static String joinTexts(Object[] values, int from, int to) {
        StringBuilder line = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (!(values[i] instanceof String) || ((String) values[i]).isEmpty()) continue;
            if (line.length() > 0) line.append(" · ");
            line.append(values[i]);
        }
        return line.toString();
    }

    private static Object field(Object obj, String... names) {
        for (String name : names) {
            try {
                return XposedHelpers.getObjectField(obj, name);
            } catch (Throwable ignored) {}
        }
        return null;
    }
    private static void postIslandRemoval(String key) {
        if (key == null) return;
        try {
            ClassLoader cl = sClassLoader;
            if (cl == null) return;
            Class<?> proxyCls = XposedHelpers.findClassIfExists("com.vivo.systemuiplugin.systemui.islands.IslandServiceProxy", cl);
            Class<?> beanCls = XposedHelpers.findClassIfExists("com.vivo.systemuiplugin.superx.bean.IslandDataBean", cl);
            if (proxyCls != null && beanCls != null) {
                Object instance = XposedHelpers.getStaticObjectField(proxyCls, "INSTANCE");
                Object bean = XposedHelpers.callStaticMethod(beanCls, "createDefaultModel");
                XposedHelpers.callMethod(bean, "setOperation", 2);
                XposedHelpers.callMethod(bean, "setId", key);
                XposedHelpers.callMethod(instance, "postIslandDataBean", bean);
                XposedBridge.log(TAG + ": Explicitly removed island for key: " + key);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed postIslandRemoval: " + t);
        }
    }

    private static Icon resolveNotificationIcon(Context ctx, String pkg, Notification notif, Bundle extras) {
        if (notif.getLargeIcon() != null) return notif.getLargeIcon();

        Object large = extras.get(Notification.EXTRA_LARGE_ICON);
        if (large instanceof Icon) {
            return (Icon) large;
        } else if (large instanceof Bitmap) {
            try {
                return Icon.createWithBitmap((Bitmap) large);
            } catch (Throwable ignored) {}
        }

        if (ctx != null) {
            try {
                PackageManager pm = ctx.getPackageManager();
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                if (ai != null && ai.icon != 0) {
                    return Icon.createWithResource(pkg, ai.icon);
                }
            } catch (Throwable ignored) {}
        }

        if (notif.getSmallIcon() != null) return notif.getSmallIcon();
        return null;
    }

    private static boolean isDownloadPaused(Notification notif, Bundle extras) {
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text != null) {
            String s = text.toString().toLowerCase();
            if (s.contains("pause") || s.contains("пауз") || s.contains("приостанов")) return true;
        }
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title != null) {
            String s = title.toString().toLowerCase();
            if (s.contains("pause") || s.contains("пауз") || s.contains("приостанов")) return true;
        }
        if (notif.actions != null) {
            for (Notification.Action action : notif.actions) {
                if (action != null && action.title != null) {
                    String actionTitle = action.title.toString().toLowerCase();
                    if (actionTitle.contains("resume") || actionTitle.contains("возобнов") || actionTitle.contains("продолж")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isDownloadBlacklisted(Bundle config, String pkg) {
        if (config == null || pkg == null) return false;
        String blacklist = config.getString(ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST, "");
        if (blacklist == null || blacklist.trim().isEmpty()) return false;
        String basePkg = pkg.contains(":") ? pkg.substring(0, pkg.indexOf(":")) : pkg;
        String lowerPkg = pkg.toLowerCase(java.util.Locale.ROOT);
        String lowerBase = basePkg.toLowerCase(java.util.Locale.ROOT);
        for (String raw : blacklist.split("[,;\\s\\n\\r]+")) {
            String token = raw.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
            if (!token.isEmpty()) {
                if (lowerPkg.equals(token) || lowerBase.equals(token) ||
                    lowerPkg.contains(token) || token.contains(lowerBase)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isDownloadPackageAllowed(Bundle config, String pkg) {
        if (config == null || pkg == null) return true;
        String basePkg = pkg.contains(":") ? pkg.substring(0, pkg.indexOf(":")) : pkg;
        String lowerPkg = pkg.toLowerCase(java.util.Locale.ROOT);
        String lowerBase = basePkg.toLowerCase(java.util.Locale.ROOT);

        ArrayList<String> enabledList = config.getStringArrayList(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES);
        if (enabledList != null) {
            for (String allowed : enabledList) {
                if (allowed != null) {
                    String lowerAllowed = allowed.toLowerCase(java.util.Locale.ROOT);
                    if (lowerPkg.equals(lowerAllowed) || lowerBase.equals(lowerAllowed)) {
                        return true;
                    }
                }
            }
        }

        String custom = config.getString(ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM, "");
        if (custom != null && !custom.trim().isEmpty()) {
            for (String raw : custom.split("[,;\\s\\n\\r]+")) {
                String token = raw.trim().replaceAll("^[\"']+|[\"']+$", "").toLowerCase(java.util.Locale.ROOT);
                if (!token.isEmpty()) {
                    if (lowerPkg.equals(token) || lowerBase.equals(token) ||
                        lowerPkg.contains(token) || token.contains(lowerBase)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static Context getContext() {
        if (sContext != null) return sContext;
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app != null) {
                sContext = app.getApplicationContext();
                return sContext;
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
