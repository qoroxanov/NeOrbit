package com.neorbit.xposed.hooks;

import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;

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

import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Synced lyrics from lrclib.net for Yandex Music, shown in the lyrics line the Vivo island
 * music card already has (lrcTvText, which takes the artist line's place).
 */
final class LyricsIsland {
    private static final String TAG = "NeOrbit-Lyrics";
    private static final Handler sMain = new Handler(Looper.getMainLooper());
    private static final Set<View> sAttached = Collections.newSetFromMap(new WeakHashMap<>());

    // Current track; touched on the main thread only.
    private static String sTrack = "";
    private static TreeMap<Long, String> sLines = new TreeMap<>();
    private static boolean sLoading;
    private static long sRetryAt; // 0: nothing to retry

    static void attach(View widget) {
        if (!sAttached.add(widget)) return;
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

    /** Null when the card must stay as Vivo draws it. */
    private static String currentLine(View widget) {
        Bundle config = ConfigReader.getConfig(widget.getContext());
        if (config == null || !config.getBoolean(ConfigConstants.KEY_ISLAND_LYRICS_ENABLED, false)) return null;
        if (!"ru.yandex.music".equals(XposedHelpers.getObjectField(widget, "mPackageName"))) return null;
        MediaController controller = YandexLikeHook.ctrl();
        if (controller == null) return null;
        MediaMetadata metadata = controller.getMetadata();
        PlaybackState state = controller.getPlaybackState();
        if (metadata == null || state == null) return null;

        String title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);
        long duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000;
        if (title == null || artist == null || duration <= 0) return null;

        String track = artist + "\n" + title + "\n" + duration;
        if (!track.equals(sTrack)) {
            sTrack = track;
            sLines = new TreeMap<>();
            sLoading = false;
            sRetryAt = 0;
            load(track, title, artist, duration);
        } else if (!sLoading && sRetryAt != 0 && SystemClock.elapsedRealtime() >= sRetryAt) {
            load(track, title, artist, duration);
        }
        if (sLines.isEmpty()) return null;

        long position = state.getPosition();
        if (state.getState() == PlaybackState.STATE_PLAYING) {
            position += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime())
                    * state.getPlaybackSpeed());
        }
        String line = Lrc.lineAt(sLines, position);
        return line.isEmpty() ? "♪" : line;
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
            TreeMap<Long, String> lines = null;
            try {
                lines = fetch(title, artist, duration);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": request failed: " + t);
            }
            TreeMap<Long, String> result = lines;
            sMain.post(() -> {
                if (!track.equals(sTrack)) return; // the track changed while loading
                sLoading = false;
                if (result != null) sLines = result;
                else sRetryAt = SystemClock.elapsedRealtime() + 60_000;
            });
        }, "NeOrbit-Lyrics").start();
    }

    /** Empty when LRCLIB has no synced lyrics for a recording of this length; throws on network errors. */
    private static TreeMap<Long, String> fetch(String title, String artist, long duration) throws Exception {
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
                TreeMap<Long, String> lines = Lrc.parse(item.getString("syncedLyrics"));
                if (!lines.isEmpty()) return lines;
            }
            return new TreeMap<>();
        } finally {
            connection.disconnect();
        }
    }
}
