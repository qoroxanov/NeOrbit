package com.neorbit.xposed.hooks;

import android.app.AndroidAppHelper;
import android.content.Context;
import android.graphics.Color;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Synced lyrics from lrclib.net for Yandex Music, shown in the lyrics line the Vivo island
 * music card already has (lrcTvText, which takes the artist line's place).
 */
final class LyricsIsland {
    private static final String TAG = "NeOrbit-Lyrics";
    private static final String YANDEX = "ru.yandex.music";
    private static final String SPOTIFY = "com.spotify.music";
    private static final String LANE = "com.kugou.viper"; // Lane installs itself under KuGou's package name

    /** Players we show lyrics for: Yandex (own text first, LRCLIB as fallback), Spotify and Lane (LRCLIB). */
    private static boolean lyricsPkg(Object pkg) {
        return YANDEX.equals(pkg) || SPOTIFY.equals(pkg) || LANE.equals(pkg);
    }

    private static MediaController controllerFor(String pkg) {
        if (YANDEX.equals(pkg)) return YandexLikeHook.ctrl();
        try {
            MediaController c = MusicIslandHook.findMediaControllerForPackage(null, pkg);
            return c != null && pkg.equals(c.getPackageName()) ? c : null;
        } catch (Throwable t) {
            return null;
        }
    }
    private static final Handler sMain = new Handler(Looper.getMainLooper());
    private static final Set<View> sAttached = Collections.newSetFromMap(new WeakHashMap<>());

    // Current track; touched on the main thread only.
    private static String sTrack = "";
    private static TreeMap<Long, String> sLines = new TreeMap<>();
    private static boolean sLoading;
    private static String sFromApp;
    private static String sRaw; // LRC text of sLines
    private static String sPlain; // text without timestamps, when there are no sLines
    private static long sRetryAt; // 0: nothing to retry

    static void attach(View widget) {
        if (!sAttached.add(widget)) return;
        FileDiag.log("Lyrics", "attached to the island music card");
        WeakReference<View> ref = new WeakReference<>(widget);
        sMain.post(new Runnable() {
            private boolean showing;

            @Override
            public void run() {
                View view = ref.get();
                if (view == null) return;
                long delay = 1000;
                try {
                    if (view.isShown()) {
                        String line = currentLine(view);
                        if (line != null) {
                            show(view, line);
                            showing = true;
                            delay = 300;
                        } else if (showing) {
                            show(view, null);
                            showing = false;
                        }
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + ": stopped: " + t);
                    return;
                }
                sMain.postDelayed(this, delay);
            }
        });
    }

    private static final Set<ClassLoader> sCardLoaders = Collections.newSetFromMap(new WeakHashMap<>());
    private static boolean sWatchingViews;

    /**
     * The large player cards have their own lyric view and show "No lyrics provided" for Yandex.
     * SystemUI loads them with Vivo's code from loaders that no package callback announces, so
     * watch for the card views themselves.
     */
    static synchronized void watchPlayerCards() {
        if (sWatchingViews) return;
        sWatchingViews = true;
        XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                View view = (View) param.thisObject;
                String name = view.getClass().getName();
                if (!name.startsWith("com.vivo.musicwidgetmix.view.")) return;
                String simple = name.substring(name.lastIndexOf('.') + 1);
                FileDiag.log("Lyr-view-" + simple, "attached " + name, 1);
                if (simple.equals("IslandMusicWidget")) {
                    // the card's own initView hook is not always installed in this process
                    try { attach(view); } catch (Throwable t) { FileDiag.log("Lyr-card", "island attach failed: " + t); }
                    return;
                }
                if (!simple.startsWith("MusicPlayPanel")) return;
                try {
                    hookPlayerState(view.getClass().getClassLoader());
                    follow(view);
                } catch (Throwable t) {
                    FileDiag.log("Lyr-card", "player card hook failed: " + t);
                }
            }
        });
    }

    /**
     * While we hold text for the playing track, report it through Vivo's own getters.
     *
     * shortcut: obfuscated names from com.vivo.musicwidgetmix 17.0.10 and 17.0.12, recheck after a Vivo update.
     */
    private static synchronized void hookPlayerState(ClassLoader cl) {
        if (!sCardLoaders.add(cl)) return;
        // musicwidgetmix 17.0.12 renamed x7.n/x7.k0 to w7.n/w7.m0 (L0/M0/J0 became N0/O0/L0).
        if (XposedHelpers.findClassIfExists("w7.m0", cl) != null) {
            sStateClass = "w7.m0"; sStateGetter = "L0"; sLrcMethod = "N0"; sIdMethod = "O0";
        } else if (XposedHelpers.findClassIfExists("x7.k0", cl) != null) {
            sStateClass = "x7.k0"; sStateGetter = "J0"; sLrcMethod = "L0"; sIdMethod = "M0";
        } else {
            hookLegacyPlayerState(cl);
            return;
        }
        Class<?> base = XposedHelpers.findClass(sStateClass.substring(0, 3) + "n", cl);
        Class<?> state = XposedHelpers.findClass(sStateClass, cl);
        XposedHelpers.findAndHookMethod(base, "G", new XC_MethodHook() { // supported events
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (lyricsFor(param.thisObject) != null) param.setResult((Integer) param.getResult() | 8);
            }
        });
        XposedHelpers.findAndHookMethod(state, sLrcMethod, new XC_MethodHook() { // LRC text
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                String lrc = lyricsFor(param.thisObject);
                if (lrc != null) param.setResult(lrc);
            }
        });
        XposedHelpers.findAndHookMethod(state, sIdMethod, new XC_MethodHook() { // music id
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                String lrc = lyricsFor(param.thisObject);
                if (lrc != null) param.setResult("neorbit:" + lrc.hashCode());
            }
        });
        FileDiag.log("Lyr-hook", "player state hooked");
    }

    // musicwidgetmix 6.x keeps all of it in s4.d0: events W0, LRC L0, music id O0, package field f.
    private static volatile boolean sLegacy;
    private static volatile String sStateClass, sStateGetter, sLrcMethod, sIdMethod;

    private static void hookLegacyPlayerState(ClassLoader cl) {
        sLegacy = true;
        Class<?> state = XposedHelpers.findClass("s4.d0", cl);
        XposedHelpers.findAndHookMethod(state, "W0", new XC_MethodHook() { // supported events
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (lyricsFor(param.thisObject) != null) param.setResult((Integer) param.getResult() | 8);
            }
        });
        XposedHelpers.findAndHookMethod(state, "L0", new XC_MethodHook() { // LRC text
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                String lrc = lyricsFor(param.thisObject);
                if (lrc != null) param.setResult(lrc);
            }
        });
        XposedHelpers.findAndHookMethod(state, "O0", new XC_MethodHook() { // music id
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                String lrc = lyricsFor(param.thisObject);
                if (lrc != null) param.setResult("neorbit:" + lrc.hashCode());
            }
        });
        FileDiag.log("Lyr-hook", "player state hooked (6.x)");
    }

    /** The view that holds lrcHelper: the card itself, or the panel inside a MusicPlayPanelContainer. */
    private static View lrcOwner(View v) {
        if (XposedHelpers.findFieldIfExists(v.getClass(), "lrcHelper") != null) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = lrcOwner(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /** Pushes new text into a card's lyric helper, since Vivo itself never announces any for Yandex. */
    private static void follow(View card) {
        WeakReference<View> ref = new WeakReference<>(card);
        sMain.post(new Runnable() {
            private String shown;
            private final PlainList list = new PlainList();

            @Override
            public void run() {
                View view = ref.get();
                if (view == null || !view.isAttachedToWindow()) {
                    list.remove();
                    return;
                }
                try {
                    View owner = lrcOwner(view);
                    Object helper = owner == null ? null : XposedHelpers.getObjectField(owner, "lrcHelper"); // created lazily
                    if (helper != null) {
                        ClassLoader loader = view.getClass().getClassLoader();
                        Object state = sLegacy
                                ? XposedHelpers.callStaticMethod(XposedHelpers.findClass("s4.d0", loader), "J0")
                                : XposedHelpers.callStaticMethod(XposedHelpers.findClass(sStateClass, loader), sStateGetter, view.getContext());
                        String lrc = lyricsFor(state);
                        Object statePkg = XposedHelpers.getObjectField(state, sLegacy ? "f" : "i");
                        if (lrc != null && !lrc.equals(shown)) {
                            XposedHelpers.callMethod(helper, sLegacy ? "b0" : "X", statePkg, true, lrc, "neorbit:" + lrc.hashCode());
                            FileDiag.log("Lyr-sent", "text sent to the player card, " + lrc.length() + " chars");
                        }
                        shown = lrc;
                        String plain = lrc == null && YANDEX.equals(XposedHelpers.getObjectField(state, sLegacy ? "f" : "i"))
                                ? sPlain : null;
                        if (plain != null) list.show(helper, plain);
                        else list.remove();
                    }
                } catch (Throwable t) {
                    FileDiag.log("Lyr-card", "player card update failed: " + t);
                    return;
                }
                sMain.postDelayed(this, 1000);
            }
        });
    }

    /**
     * Plain text as a list the user scrolls, over the card's lyric view. No line is highlighted:
     * there are no timestamps, and inventing them would be wrong.
     */
    private static final class PlainList {
        private ScrollView scroll;
        private View lyricView;
        private View blankView;
        private int lyricVisibility;
        private int blankVisibility;

        void show(Object helper, String text) {
            if (scroll == null) {
                View lyrics = (View) XposedHelpers.getObjectField(helper, "f");
                View blank = (View) XposedHelpers.getObjectField(helper, sLegacy ? "h" : "g");
                if (lyrics == null || !(lyrics.getParent() instanceof ViewGroup)) return;
                ViewGroup parent = (ViewGroup) lyrics.getParent();
                lyricView = lyrics;
                blankView = blank;
                lyricVisibility = lyrics.getVisibility();
                blankVisibility = blank == null ? View.GONE : blank.getVisibility();

                Context context = parent.getContext();
                TextView body = new TextView(context);
                body.setTextColor(Color.WHITE);
                body.setShadowLayer(4, 0, 1, 0x80000000);
                body.setTextSize(18);
                body.setLineSpacing(0, 1.2f);
                int side = (int) (24 * context.getResources().getDisplayMetrics().density);
                body.setPadding(side, side / 2, side, side);
                scroll = new ScrollView(context);
                scroll.setVerticalFadingEdgeEnabled(true);
                scroll.addView(body);
                // The card must not take the swipe away from the list.
                scroll.setOnTouchListener((v, event) -> {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return false;
                });
                parent.addView(scroll, parent.indexOfChild(lyrics), lyrics.getLayoutParams());
                FileDiag.log("Lyr-plain", "list added to " + parent.getClass().getSimpleName());
            }
            TextView body = (TextView) scroll.getChildAt(0);
            if (!text.contentEquals(body.getText())) {
                body.setText(text);
                scroll.scrollTo(0, 0);
            }
            // Vivo switches its own views back on now and then.
            lyricView.setVisibility(View.GONE);
            if (blankView != null) blankView.setVisibility(View.GONE);
        }

        void remove() {
            if (scroll == null) return;
            if (scroll.getParent() instanceof ViewGroup) ((ViewGroup) scroll.getParent()).removeView(scroll);
            lyricView.setVisibility(lyricVisibility);
            if (blankView != null) blankView.setVisibility(blankVisibility);
            scroll = null;
        }
    }

    /** LRC for Vivo's player state object, or null if it is not on Yandex or we have none. */
    private static String lyricsFor(Object state) {
        try {
            Object player = XposedHelpers.getObjectField(state, sLegacy ? "f" : "i"); // package name; "j" is the music id
            FileDiag.log("Lyr-player", "card state is on " + player);
            if (!lyricsPkg(player)) return null;
            return currentLyrics(AndroidAppHelper.currentApplication(), (String) player) == null ? null : sRaw;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Null when the card must stay as Vivo draws it. */
    private static String currentLine(View widget) {
        Object pkg = XposedHelpers.getObjectField(widget, "mPackageName");
        if (!lyricsPkg(pkg)) return null;
        PlaybackState state = currentLyrics(widget.getContext(), (String) pkg);
        if (state == null) return null;
        long position = state.getPosition();
        if (state.getState() == PlaybackState.STATE_PLAYING) {
            position += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime())
                    * state.getPlaybackSpeed());
        }
        String line = Lrc.lineAt(sLines, position);
        return line.isEmpty() ? "♪" : line;
    }

    /** Loads sLines/sRaw for the playing Yandex track; returns its playback state if there is text. */
    private static synchronized PlaybackState currentLyrics(Context context, String pkg) {
        if (context == null) return null;
        Bundle config = ConfigReader.getConfig(context);
        if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_LYRICS_ENABLED, false)) return null;
        MediaController controller = controllerFor(pkg);
        if (controller == null) {
            FileDiag.log("Lyr-session", "no Yandex media session");
            return null;
        }
        MediaMetadata metadata = controller.getMetadata();
        PlaybackState state = controller.getPlaybackState();
        if (metadata == null || state == null) return null;

        sPlain = null;
        String title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);
        long duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000;
        if (title == null || artist == null || duration <= 0) return null;

        String track = artist + "\n" + title + "\n" + duration;
        // Text from Yandex Music itself (YandexLyricsHook) wins over LRCLIB.
        Bundle extras = controller.getExtras();
        String fromApp = extras != null
                && YandexLyricsHook.trackKey(metadata).equals(extras.getString(YandexLyricsHook.EXTRA_TRACK))
                ? extras.getString(YandexLyricsHook.EXTRA_LRC) : null;
        if (fromApp != null) {
            if (!fromApp.equals(sFromApp) || !track.equals(sTrack)) {
                sFromApp = fromApp;
                sTrack = track;
                sLines = Lrc.parse(fromApp);
                sRaw = fromApp;
                FileDiag.log("Lyrics", "got " + sLines.size() + " lines from Yandex Music");
                sLoading = false;
                sRetryAt = 0;
            }
        } else if (!track.equals(sTrack)) {
            sTrack = track;
            sLines = new TreeMap<>();
            sLoading = false;
            sRetryAt = 0;
            load(track, title, artist, duration);
        } else if (!sLoading && sRetryAt != 0 && SystemClock.elapsedRealtime() >= sRetryAt) {
            load(track, title, artist, duration);
        }
        if (sLines.isEmpty()) {
            if (extras != null
                    && YandexLyricsHook.trackKey(metadata).equals(extras.getString(YandexLyricsHook.EXTRA_TRACK))) {
                sPlain = extras.getString(YandexLyricsHook.EXTRA_TEXT);
            }
            FileDiag.log("Lyr-empty", "no lines yet, text from app: " + (fromApp != null));
            return null;
        }
        return state;
    }

    private static void show(View widget, String line) {
        View artist = (View) XposedHelpers.getObjectField(widget, "artistNameText");
        View lyrics = (View) XposedHelpers.getObjectField(widget, "lrcTvText");
        if (line != null && !line.equals(XposedHelpers.callMethod(lyrics, "getText"))) {
            XposedHelpers.callMethod(lyrics, "setText", line);
            XposedHelpers.callMethod(lyrics, "startMarquee");
        }
        artist.setVisibility(line == null ? View.VISIBLE : View.GONE);
        lyrics.setVisibility(line == null ? View.GONE : View.VISIBLE);
    }

    private static void load(String track, String title, String artist, long duration) {
        sLoading = true;
        sRetryAt = 0;
        new Thread(() -> {
            String lrc = null;
            try {
                lrc = fetch(title, artist, duration);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": request failed: " + t);
            }
            String result = lrc;
            sMain.post(() -> {
                if (!track.equals(sTrack)) return; // the track changed while loading
                if (!sLoading) return; // the app's own text arrived meanwhile
                sLoading = false;
                if (result != null) {
                    sRaw = result;
                    sLines = Lrc.parse(result);
                }
                else sRetryAt = SystemClock.elapsedRealtime() + 60_000;
            });
        }, "NeOrbit-Lyrics").start();
    }

    /** Empty when LRCLIB has no synced lyrics for a recording of this length; throws on network errors. */
    private static String fetch(String title, String artist, long duration) throws Exception {
        String url = "https://lrclib.net/api/search?track_name=" + Uri.encode(title)
                + "&artist_name=" + Uri.encode(artist);
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        // LRCLIB asks clients to name themselves; deliberately no personal data here.
        connection.setRequestProperty("User-Agent", "AndroidIslandLyrics/1.0");
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) body.write(buffer, 0, n);
            JSONArray found = new JSONArray(body.toString("UTF-8"));
            // Another version of the song would be out of sync, so the length must match.
            for (int i = 0; i < found.length(); i++) {
                JSONObject item = found.getJSONObject(i);
                if (item.isNull("syncedLyrics") || Math.abs(item.optDouble("duration") - duration) > 2) continue;
                String lrc = item.getString("syncedLyrics");
                if (!Lrc.parse(lrc).isEmpty()) return lrc;
            }
            return "";
        } finally {
            connection.disconnect();
        }
    }
}
