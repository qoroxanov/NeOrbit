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

    // Where vivo keeps its player views; the package differs between musicwidgetmix versions.
    private static final String[] VIEW_PACKAGES = {
            "com.vivo.musicwidgetmix.view.",
            "com.vivo.musicwidgetmix.view.steep.",
            "com.vivo.musicwidgetmix.view.steep.cardview."};

    static Class<?> findView(ClassLoader cl, String simple) {
        for (String pkg : VIEW_PACKAGES) {
            Class<?> c = XposedHelpers.findClassIfExists(pkg + simple, cl);
            if (c != null) {
                FileDiag.log("YPl-install", simple + " found as " + c.getName());
                return c;
            }
        }
        FileDiag.log("YPl-install", simple + " MISSING in " + java.util.Arrays.toString(VIEW_PACKAGES));
        return null;
    }

    public static void install(ClassLoader cl) {
        try {
            Class<?> panel = findView(cl, "MusicControlPanelView");
            if (panel == null) {
                XposedBridge.log(TAG + ": MusicControlPanelView not found");
                return;
            }
            XposedHelpers.findAndHookMethod(panel, "isFavoriteEnable", new Mode(Mode.ENABLED));
            // by name: the MenuItemView parameter type moves between packages
            XposedBridge.hookAllMethods(panel, "onFavoriteItemClick", new Mode(Mode.CLICK));
            XposedHelpers.findAndHookMethod(panel, "setFavorite", boolean.class, new Mode(Mode.SET));
            XposedBridge.log(TAG + ": hooked favorite button for " + YANDEX_PKG); FileDiag.log("YPl-install", "favorite hooked");
            StringBuilder m = new StringBuilder();
            for (java.lang.reflect.Method x : panel.getDeclaredMethods()) m.append(x.getName()).append(' ');
            FileDiag.log("YPl-install", "panel methods: " + m);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook failed: " + t); FileDiag.log("YPl-install", "favorite hook failed: " + t);
        }
        // independent of the like button: one failing must not take the other down
        hookPlaylist(cl);
    }

    // Bit of the vivo "support event" mask that shows the playlist (list) icon, see utils.h1.a().
    private static final int SUPPORT_PLAY_LIST = 256;
    // Same mask: the repeat-mode icon.
    private static final int SUPPORT_LOOP = 128;
    // Repeat-one state we last sent; the session does not report it back.
    private static boolean sRepeatOne = false;

    /**
     * Shows the "Плейлист" icon for Yandex Music and opens the Yandex player on tap.
     * Vivo builds the icon from a per-package support mask (utils.h1.a) and has no list backend
     * for Yandex, so the tap is taken over instead of letting vivo open its own (empty) list.
     */
    private static void hookPlaylist(ClassLoader cl) {
        try {
            // The per-package support mask: utils.h1 on 17.x, utils.b1 on 6.2.7.2. Same static a(String)->int.
            Class<?> h1 = null;
            for (String n : new String[]{"h1", "b1"}) {
                Class<?> c = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.utils." + n, cl);
                try {
                    if (c != null && c.getDeclaredMethod("a", String.class).getReturnType() == int.class) { h1 = c; break; }
                } catch (Throwable ignored) {}
            }
            FileDiag.log("YPl-install", h1 == null ? "support mask class (utils.h1/b1) MISSING, playlist/repeat icons will not show"
                    : "support mask class " + h1.getName());
            if (h1 != null) {
                XposedHelpers.findAndHookMethod(h1, "a", String.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (SPOTIFY_PKG.equals(param.args[0]) && param.getResult() instanceof Integer) {
                            param.setResult((Integer) param.getResult() | SUPPORT_PLAY_LIST | SUPPORT_LOOP);
                        }
                        if (YANDEX_PKG.equals(param.args[0]) && param.getResult() instanceof Integer) {
                            FileDiag.log("YPl-mask", "h1.a -> " + param.getResult());
                            param.setResult((Integer) param.getResult() | SUPPORT_PLAY_LIST | SUPPORT_LOOP);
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
                        if (LANE_PKG.equals(pkg)) return;
                        boolean spotify = SPOTIFY_PKG.equals(pkg);
                        if (!YANDEX_PKG.equals(pkg) && !spotify && !yandexSessionLive()) return;
                        android.view.View panelView = (android.view.View) param.thisObject;
                        MediaController pc = spotify ? spotifyCtrl() : ctrl();
                        if (!showQueue(panelView, pc, spotify ? "Spotify" : "Яндекс Музыку")) openPlayer(panelView.getContext(), pc, spotify ? SPOTIFY_PKG : YANDEX_PKG);
                        param.setResult(null);
                    } catch (Throwable t) {
                        FileDiag.log("YPl-click", "failed: " + t);
                        XposedBridge.log(TAG + ": playlist click failed: " + t);
                    }
                }
            };
            sLoader = cl;
            // the music card helper: o8.u0 on 17.x, e5.k0 on 6.2.7.2
            Class<?> slide = XposedHelpers.findClassIfExists("o8.u0", cl);
            if (slide == null) slide = XposedHelpers.findClassIfExists("e5.k0", cl);
            FileDiag.log("YPl-install", "card helper " + (slide == null ? "MISSING" : slide.getName()));
            if (slide != null) {
                XposedBridge.hookAllConstructors(slide, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        sSlide = new WeakReference<Object>(param.thisObject);
                    }
                });
            }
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
            XC_MethodHook loop = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object pkg = XposedHelpers.getObjectField(param.thisObject, "playPackageName");
                        if (SPOTIFY_PKG.equals(pkg)) {
                            spotifyRepeat(param.thisObject);
                            param.setResult(null);
                            return;
                        }
                        if (LANE_PKG.equals(pkg)) return;
                        if (!YANDEX_PKG.equals(pkg) && !yandexSessionLive()) return;
                        MediaController c = ctrl();
                        if (c == null) return;
                        sRepeatOne = !sRepeatOne;
                        // What androidx MediaSessionCompat / media3 listen for: 0 = off, 1 = one track.
                        android.os.Bundle b = new android.os.Bundle();
                        b.putInt("android.support.v4.media.session.action.ARGUMENT_REPEAT_MODE", sRepeatOne ? 1 : 0);
                        b.putInt("android.support.v4.media.session.REPEAT_MODE", sRepeatOne ? 1 : 0);
                        c.getTransportControls().sendCustomAction(
                                "android.support.v4.media.session.action.SET_REPEAT_MODE", b);
                        // Vivo loop modes: 2 = repeat one, 3 = repeat list (plain play).
                        XposedHelpers.callMethod(param.thisObject, "setLoopMode", sRepeatOne ? 2 : 3);
                        FileDiag.log("YPl-loop", "repeat one -> " + sRepeatOne);
                        param.setResult(null);
                    } catch (Throwable t) {
                        FileDiag.log("YPl-loop", "failed: " + t);
                    }
                }
            };
            for (String name : new String[]{"MusicPlayPanel", "MusicPlayPanelFlip", "MusicPlayPanelLand"}) {
                Class<?> c = findView(cl, name);
                if (c == null) continue;
                try {
                    XposedHelpers.findAndHookMethod(c, "onListIconClicked", int.class, boolean.class, click);
                    XposedHelpers.findAndHookMethod(c, "onLoopModeIconClicked", boolean.class, loop);
                } catch (Throwable t) {
                    FileDiag.log("YPl-install", name + " click hooks failed: " + t);
                }
            }
            XposedBridge.log(TAG + ": hooked playlist button for " + YANDEX_PKG); FileDiag.log("YPl-install", "playlist hooked");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": playlist hook failed: " + t); FileDiag.log("YPl-install", "playlist hook failed: " + t);
        }
    }

    /**
     * Own playlist card over the panel: the queue the Yandex session exposes (a few tracks around
     * the current one; the app does not publish more). Tap = skip to that track.
     * Vivo's own list is bound to its music backend, so it is not reused.
     */
    private static boolean showQueue(final android.view.View panel, final MediaController c, final String appName) {
        List<android.media.session.MediaSession.QueueItem> q = c == null ? null : c.getQueue();
        FileDiag.log("YPl-queue", "size=" + (q == null ? -1 : q.size()));
        if (q == null || q.isEmpty()) return false;
        final Context ctx = panel.getContext();
        final float d = ctx.getResources().getDisplayMetrics().density;
        long active = c.getPlaybackState() == null ? -1 : c.getPlaybackState().getActiveQueueItemId();

        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (16 * d);
        box.setPadding(pad, pad, pad, pad);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xF0202024);
        bg.setCornerRadius(28 * d);
        box.setBackground(bg);

        final android.widget.PopupWindow[] win = new android.widget.PopupWindow[1];
        box.addView(row(ctx, d, "Плейлист", null, false, null));
        for (int i = 0; i < q.size() && i < 20; i++) {
            final android.media.session.MediaSession.QueueItem it = q.get(i);
            CharSequence t = it.getDescription().getTitle();
            boolean cur = it.getQueueId() == active;
            box.addView(row(ctx, d, t == null ? "—" : t.toString(), it.getDescription().getSubtitle(), cur,
                    new android.view.View.OnClickListener() {
                        @Override
                        public void onClick(android.view.View v) {
                            try { c.getTransportControls().skipToQueueItem(it.getQueueId()); } catch (Throwable ignored) {}
                            win[0].dismiss();
                        }
                    }));
        }
        box.addView(row(ctx, d, "Открыть " + appName, null, false, new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                win[0].dismiss();
                try { openPlayer(ctx, c, "Spotify".equals(appName) ? SPOTIFY_PKG : YANDEX_PKG); } catch (Throwable ignored) {}
                closeCard(ctx);
            }
        }));

        int w = panel.getWidth() > 0 ? (int) (panel.getWidth() * 0.92f) : (int) (320 * d);
        win[0] = new android.widget.PopupWindow(box, w, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, true);
        win[0].setOutsideTouchable(true);
        win[0].setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        win[0].showAtLocation(panel.getRootView(), android.view.Gravity.CENTER, 0, 0);
        return true;
    }

    private static android.view.View row(Context ctx, float d, String title, CharSequence sub, boolean current,
                                         android.view.View.OnClickListener click) {
        android.widget.LinearLayout r = new android.widget.LinearLayout(ctx);
        r.setOrientation(android.widget.LinearLayout.VERTICAL);
        int v = (int) (10 * d);
        r.setPadding(0, v, 0, v);
        android.widget.TextView t = new android.widget.TextView(ctx);
        t.setText(title);
        t.setTextSize(click == null ? 18 : 15);
        t.setTextColor(current ? 0xFFFFD54F : 0xFFFFFFFF);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (click == null || current) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        r.addView(t);
        if (sub != null && sub.length() > 0) {
            android.widget.TextView s2 = new android.widget.TextView(ctx);
            s2.setText(sub);
            s2.setTextSize(12);
            s2.setTextColor(0x99FFFFFF);
            s2.setSingleLine(true);
            s2.setEllipsize(android.text.TextUtils.TruncateAt.END);
            r.addView(s2);
        }
        if (click != null) r.setOnClickListener(click);
        return r;
    }

    private static boolean yandexSessionLive() {
        MediaController c = ctrl();
        if (c == null || c.getPlaybackState() == null) return false;
        int st = c.getPlaybackState().getState();
        return st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED;
    }

    // MusicCardSlideHelper (o8.u0): owns the whole vivo music card, G0() is its "dismissCard".
    private static volatile WeakReference<Object> sSlide = new WeakReference<Object>(null);
    private static ClassLoader sLoader;

    /** Closes the whole vivo card, so only the Yandex app stays on screen. */
    private static void closeCard(Context ctx) {
        try {
            Object helper = sSlide.get();
            if (helper != null) XposedHelpers.callMethod(helper, "G0");
            FileDiag.log("YPl-close", "G0 on helper=" + (helper != null));
        } catch (Throwable t) {
            FileDiag.log("YPl-close", "G0 failed: " + t);
        }
        try {
            Class<?> l = XposedHelpers.findClassIfExists("com.vivo.musicwidgetmix.utils.l", sLoader);
            if (l != null) XposedHelpers.callStaticMethod(l, "b", ctx); // collapse the status bar / panels
        } catch (Throwable ignored) {}
    }

    /** The player screen of the session (queue is one tap away there); the app's launcher as a fallback. */
    private static void openYandexPlayer(Context ctx) throws Exception {
        openPlayer(ctx, ctrl(), YANDEX_PKG);
    }

    private static void openPlayer(Context ctx, MediaController c, String pkg) throws Exception {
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
        Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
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
            watch(likeCtrl());
            if (isYandexActive()) param.setResult(Boolean.TRUE);
        }

        @Override
        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
            sPanel = new WeakReference<Object>(param.thisObject);
            try {
                if (mode == CLICK) {
                    if (!isYandexActive()) return;
                    MediaController c = likeCtrl();
                    PlaybackState.CustomAction like = likeAction(c);
                    sendLike(c, like, ((android.view.View) param.thisObject).getContext());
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
                    param.args[0] = liked(likeAction(likeCtrl()));
                }
            } catch (Throwable t) {
                sBypass = false;
                XposedBridge.log(TAG + ": like failed: " + t);
            }
        }
    }

    /**
     * Lane takes custom commands only from the system's own media controls (media3 knows them by the package name
     * com.android.systemui), and ignores the island, which calls as com.vivo.systemuiplugin. Both share one uid,
     * so the command can carry that name. In any other process this throws and the plain send is used.
     */
    private static void sendLike(MediaController c, PlaybackState.CustomAction like, Context ctx) {
        if (LANE_PKG.equals(c.getPackageName())) {
            try {
                Context asSystemUi = new android.content.ContextWrapper(ctx) {
                    @Override
                    public String getPackageName() {
                        return "com.android.systemui";
                    }

                    @Override
                    public String getOpPackageName() {
                        return "com.android.systemui";
                    }
                };
                new MediaController(asSystemUi, c.getSessionToken()).getTransportControls()
                        .sendCustomAction(like, like.getExtras());
                return;
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": send as SystemUI failed: " + t);
            }
        }
        c.getTransportControls().sendCustomAction(like, null);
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
        boolean now = liked(likeAction(likeCtrl()));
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

    private static final String SPOTIFY_PKG = "com.spotify.music";
    // Lane installs itself under KuGou's package name
    private static final String LANE_PKG = "com.kugou.viper";

    /** The session the like button talks to: the playing one of Yandex Music / Spotify / Lane. */
    static MediaController likeCtrl() {
        MediaController y = ctrl();
        MediaController s = null;
        try {
            s = MusicIslandHook.findMediaControllerForPackage(null, SPOTIFY_PKG);
            if (s != null && !SPOTIFY_PKG.equals(s.getPackageName())) s = null;
        } catch (Throwable ignored) {}
        MediaController lane = null;
        try {
            lane = MusicIslandHook.findMediaControllerForPackage(null, LANE_PKG);
            if (lane != null && !LANE_PKG.equals(lane.getPackageName())) lane = null;
        } catch (Throwable ignored) {}
        if (isPlaying(y)) return y;
        if (isPlaying(s)) return s;
        if (isPlaying(lane)) return lane;
        return y != null ? y : s != null ? s : lane;
    }

    static MediaController spotifyCtrl() {
        try {
            MediaController s = MusicIslandHook.findMediaControllerForPackage(null, SPOTIFY_PKG);
            return s != null && SPOTIFY_PKG.equals(s.getPackageName()) ? s : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Spotify's repeat is a custom action that cycles off -> all -> one; its name says what the next tap does. */
    private static void spotifyRepeat(final Object panel) {
        MediaController c = spotifyCtrl();
        PlaybackState.CustomAction a = customAction(c, "повтор", "repeat");
        if (a == null) return;
        c.getTransportControls().sendCustomAction(a, null);
        sMain.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    PlaybackState.CustomAction now = customAction(spotifyCtrl(), "повтор", "repeat");
                    String n = now == null ? "" : now.getName().toString().toLowerCase(Locale.ROOT);
                    // "next tap switches repeat off" means it is on "one track" now
                    XposedHelpers.callMethod(panel, "setLoopMode", n.startsWith("выключ") || n.startsWith("turn off") ? 2 : 3);
                } catch (Throwable ignored) {}
            }
        }, 500);
    }

    private static PlaybackState.CustomAction customAction(MediaController c, String... words) {
        try {
            if (c == null || c.getPlaybackState() == null || c.getPlaybackState().getCustomActions() == null) return null;
            for (PlaybackState.CustomAction a : c.getPlaybackState().getCustomActions()) {
                if (a.getName() == null) continue;
                String name = a.getName().toString().toLowerCase(Locale.ROOT);
                for (String w : words) if (name.contains(w)) return a;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isPlaying(MediaController c) {
        return c != null && c.getPlaybackState() != null
                && c.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
    }

    /** Spotify's and Lane's like is a custom action whose name says what a tap does ("Удалить из коллекции"). */
    private static boolean spotifyLike(String name) {
        return name.contains("коллекц") || name.contains("collection") || name.contains("library")
                || name.contains("liked songs") || name.contains("любимы") || name.contains("favorite")
                || name.contains("favourite");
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
                if (name.startsWith("нравится") || name.startsWith("like") || spotifyLike(name)) return a;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** True if the like action is set (not "не выбрано"). */
    static boolean liked(PlaybackState.CustomAction a) {
        if (a == null || a.getName() == null) return false;
        String name = a.getName().toString().toLowerCase(Locale.ROOT);
        if (spotifyLike(name)) {
            // the action names what a tap does: add = not liked yet, remove = liked
            return !(name.startsWith("добав") || name.startsWith("сохран") || name.startsWith("add")
                    || name.startsWith("save"));
        }
        return !(name.endsWith("не выбрано") || name.endsWith("not selected"));
    }

    static boolean isYandexActive() {
        try {
            MediaController c = likeCtrl();
            if (c == null || c.getPlaybackState() == null) return false;
            int state = c.getPlaybackState().getState();
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED) {
                return likeAction(c) != null;
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
