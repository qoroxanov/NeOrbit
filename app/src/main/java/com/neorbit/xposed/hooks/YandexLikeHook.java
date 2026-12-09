package com.neorbit.xposed.hooks;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;

import com.neorbit.xposed.FileDiag;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Makes the favourite (like) button in the Vivo music panel work for Yandex Music.
 * Vivo only shows its like button for its own players; this sends the Yandex
 * "Нравится" custom action to the player session instead.
 * Ported from the smali of NeOrigin 0.6.6 (YandexLikeHook).
 * Also enables the "Плейлист" button, see hookPlaylist.
 */
public class YandexLikeHook {
    private static final String TAG = "NeOrbit-YandexLike";
    private static final String YANDEX_PKG = "ru.yandex.music";

    // Set while we call setFavorite ourselves, so our own hook does not rewrite that call.
    private static volatile boolean sBypass = false;

    // The Vivo panel, so its like icon can follow changes made inside the Yandex app.
    private static volatile WeakReference<Object> sPanel = new WeakReference<Object>(null);
    private static MediaController sWatched;
    private static final Handler sMain = new Handler(Looper.getMainLooper());
    private static final MediaController.Callback sCallback = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            refreshPanel();
        }
    };

    public static void install(ClassLoader cl) {
        try {
            Class<?> panel = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.view.MusicControlPanelView", cl);
            Class<?> item = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.view.steep.cardview.MenuItemView", cl);
            if (panel == null || item == null) {
                XposedBridge.log(TAG + ": classes not found");
                return;
            }
            XposedHelpers.findAndHookMethod(panel, "isFavoriteEnable", new Mode(Mode.ENABLED));
            XposedHelpers.findAndHookMethod(panel, "onFavoriteItemClick", item, new Mode(Mode.CLICK));
            XposedHelpers.findAndHookMethod(panel, "setFavorite", boolean.class, new Mode(Mode.SET));
            XposedBridge.log(TAG + ": hooked favorite button for " + YANDEX_PKG);
            hookPlaylist(cl);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook failed: " + t);
        }
    }

    // Bit of the vivo "support event" mask that shows the playlist (list) icon, see utils.h1.a().
    private static final int SUPPORT_PLAY_LIST = 256;

    /**
     * Shows the "Плейлист" icon for Yandex Music and opens the Yandex player on tap.
     * Vivo builds the icon from a per-package support mask (utils.h1.a) and has no list backend
     * for Yandex, so the tap is taken over instead of letting vivo open its own (empty) list.
     */
    private static void hookPlaylist(ClassLoader cl) {
        try {
            Class<?> h1 = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.utils.h1", cl);
            if (h1 != null) {
                XposedHelpers.findAndHookMethod(h1, "a", String.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (YANDEX_PKG.equals(param.args[0]) && param.getResult() instanceof Integer) {
                            FileDiag.log("YPl-mask", "h1.a -> " + param.getResult());
                            param.setResult((Integer) param.getResult() | SUPPORT_PLAY_LIST);
                        }
                    }
                });
            }
            XC_MethodHook click = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object pkg = XposedHelpers.getObjectField(param.thisObject, "playPackageName");
                        FileDiag.log("YPl-click", "onListIconClicked pkg=" + pkg + " args=" + param.args[0] + "," + param.args[1]);
                        // The panel's package field is only set for players vivo knows, so also
                        // trust a live Yandex session (same idea as the like button).
                        if (!YANDEX_PKG.equals(pkg) && !yandexSessionLive()) return;
                        openYandexPlayer(((android.view.View) param.thisObject).getContext());
                        param.setResult(null);
                    } catch (Throwable t) {
                        FileDiag.log("YPl-click", "failed: " + t);
                        XposedBridge.log(TAG + ": playlist click failed: " + t);
                    }
                }
            };
            Class<?> k1 = XposedHelpers.findClassIfExists("o8.k1", cl);
            if (k1 != null) {
                XposedHelpers.findAndHookMethod(k1, "onClick", android.view.View.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            android.view.View v = (android.view.View) param.args[0];
                            FileDiag.log("YPl-k1", "onClick id=" + (v == null ? -1 : v.getId())
                                    + " K=" + XposedHelpers.getBooleanField(param.thisObject, "K")
                                    + " y=" + XposedHelpers.getIntField(param.thisObject, "y")
                                    + " u=" + XposedHelpers.getBooleanField(param.thisObject, "u")
                                    + " listener=" + (XposedHelpers.getObjectField(param.thisObject, "z") != null), 20);
                        } catch (Throwable ignored) {}
                    }
                });
            }
            for (String name : new String[]{"MusicPlayPanel", "MusicPlayPanelFlip", "MusicPlayPanelLand"}) {
                Class<?> c = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.view.steep.cardview." + name, cl);
                if (c != null) XposedHelpers.findAndHookMethod(c, "onListIconClicked", int.class, boolean.class, click);
            }
            XposedBridge.log(TAG + ": hooked playlist button for " + YANDEX_PKG);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": playlist hook failed: " + t);
        }
    }

    private static boolean yandexSessionLive() {
        MediaController c = ctrl();
        if (c == null || c.getPlaybackState() == null) return false;
        int st = c.getPlaybackState().getState();
        return st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED;
    }

    /** The player screen of the session (queue is one tap away there); the app's launcher as a fallback. */
    private static void openYandexPlayer(Context ctx) throws Exception {
        MediaController c = ctrl();
        PendingIntent pi = c == null ? null : c.getSessionActivity();
        FileDiag.log("YPl-open", "ctrl=" + (c != null) + " sessionActivity=" + (pi != null));
        if (pi != null) {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                // The panel is not the foreground app; opt in to starting the activity from here.
                android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
                o.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                pi.send(ctx, 0, null, null, null, null, o.toBundle());
            } else {
                pi.send();
            }
            return;
        }
        Intent i = ctx.getPackageManager().getLaunchIntentForPackage(YANDEX_PKG);
        if (i != null) ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static final class Mode extends XC_MethodHook {
        static final int ENABLED = 0;
        static final int CLICK = 1;
        static final int SET = 2;

        private final int mode;

        Mode(int mode) {
            this.mode = mode;
        }

        @Override
        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
            if (mode != ENABLED) return;
            watch(ctrl());
            if (isYandexActive()) param.setResult(Boolean.TRUE);
        }

        @Override
        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
            sPanel = new WeakReference<Object>(param.thisObject);
            try {
                if (mode == CLICK) {
                    if (!isYandexActive()) return;
                    MediaController c = ctrl();
                    PlaybackState.CustomAction like = likeAction(c);
                    c.getTransportControls().sendCustomAction(like, null);
                    boolean nowLiked = !liked(like);
                    sBypass = true;
                    try {
                        XposedHelpers.callMethod(param.thisObject, "setFavorite", nowLiked);
                    } finally {
                        sBypass = false;
                    }
                    param.setResult(null);
                } else if (mode == SET) {
                    if (sBypass) return;
                    if (!isYandexActive()) return;
                    param.args[0] = liked(likeAction(ctrl()));
                }
            } catch (Throwable t) {
                sBypass = false;
            }
        }
    }

    /** Listen to the Yandex session, so the panel is refreshed when the app changes the like. */
    static void watch(MediaController c) {
        if (c == null || c == sWatched) return;
        try {
            if (sWatched != null) sWatched.unregisterCallback(sCallback);
            sWatched = c;
            c.registerCallback(sCallback, sMain);
        } catch (Throwable ignored) {}
    }

    /** Sets the panel's like icon to the state the Yandex session has now. */
    static void refreshPanel() {
        Object panel = sPanel.get();
        if (panel == null) return;
        boolean now = liked(likeAction(ctrl()));
        sBypass = true;
        try {
            XposedHelpers.callMethod(panel, "setFavorite", now);
        } catch (Throwable ignored) {
        } finally {
            sBypass = false;
        }
    }

    /** Yandex Music session, or null if it is not running. */
    static MediaController ctrl() {
        try {
            MediaController c = MusicIslandHook.findMediaControllerForPackage(null, YANDEX_PKG);
            if (c == null || !YANDEX_PKG.equals(c.getPackageName())) return null;
            return c;
        } catch (Throwable t) {
            return null;
        }
    }

    /** The "like" custom action of the session, or null. */
    static PlaybackState.CustomAction likeAction(MediaController c) {
        try {
            if (c == null || c.getPlaybackState() == null) return null;
            List<PlaybackState.CustomAction> actions = c.getPlaybackState().getCustomActions();
            if (actions == null) return null;
            for (PlaybackState.CustomAction a : actions) {
                if (a.getName() == null) continue;
                String name = a.getName().toString().toLowerCase(Locale.ROOT);
                if (name.startsWith("нравится") || name.startsWith("like")) return a;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** True if the like action is set (not "не выбрано"). */
    static boolean liked(PlaybackState.CustomAction a) {
        if (a == null || a.getName() == null) return false;
        String name = a.getName().toString().toLowerCase(Locale.ROOT);
        return !(name.endsWith("не выбрано") || name.endsWith("not selected"));
    }

    static boolean isYandexActive() {
        try {
            MediaController c = ctrl();
            if (c == null || c.getPlaybackState() == null) return false;
            int state = c.getPlaybackState().getState();
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED) {
                return likeAction(c) != null;
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
