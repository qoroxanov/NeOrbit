package com.neorbit.xposed.hooks;

import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Runs inside Yandex Music. Asks the app's own lyrics repository for the playing track (the app
 * signs and authorizes the request itself) and adds the LRC text to the media session metadata,
 * where the island reads it. No token or key is read or stored.
 *
 * shortcut: the short class names (g5m/ny8, lxl/sv8) are from Yandex Music 2026.12.1 / 2026.11.4; after an app update
 * the hook only logs a failure and the island falls back to LRCLIB.
 */
public class YandexLyricsHook {
    private static final String TAG = "NeOrbit-YaLyrics";
    // Session extras, not metadata: rebuilding metadata rescales the cover and ran out of memory.
    static final String EXTRA_LRC = "com.neorbit.lyrics.lrc";
    static final String EXTRA_TRACK = "com.neorbit.lyrics.track";
    static final String EXTRA_TEXT = "com.neorbit.lyrics.text"; // no timestamps
    private static final Handler sMain = new Handler(Looper.getMainLooper());

    // Track id to LRC; "" while requested or when there is none.
    private static final Map<String, String> sCache = new ConcurrentHashMap<>();
    // Track id to plain text, for tracks without synced lyrics.
    private static final Map<String, String> sPlain = new ConcurrentHashMap<>();
    // Continuations we handed to the app, mapped to what they wait for.
    private static final Map<Object, Request> sWaiting = new IdentityHashMap<>();

    private static final class Request {
        final String id;
        final long durationMs;
        final String format; // "LRC" or "TEXT"

        Request(String id, long durationMs, String format) {
            this.id = id;
            this.durationMs = durationMs;
            this.format = format;
        }
    }

    // The session's media id is not the track id, so remember the app's Track objects by duration.
    private static final Map<Long, Set<Object>> sTracks = new LinkedHashMap<Long, Set<Object>>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Set<Object>> eldest) {
            return size() > 500;
        }
    };

    // Main thread only.
    private static Object sRepository;
    private static volatile MediaSession sSession;
    private static volatile MediaMetadata sMetadata;
    private static volatile Bundle sAppExtras;

    private static ClassLoader sLoader;

    // Obfuscated names per Yandex Music version: 2026.12.1 first, 2026.11.4 after.
    private static final String[] CONTINUATION_NAMES = {"g5m", "lxl"};
    private static final String[] SUSPENDED_NAMES = {"ny8", "sv8"};

    private static Class<?> firstClass(ClassLoader cl, String[] names) {
        for (int i = 0; i < names.length - 1; i++) {
            try {
                return XposedHelpers.findClass(names[i], cl);
            } catch (XposedHelpers.ClassNotFoundError ignored) {
            }
        }
        return XposedHelpers.findClass(names[names.length - 1], cl); // throws if none matched
    }

    public static void hook(ClassLoader cl) {
        sLoader = cl;
        try {
            Class<?> repository = XposedHelpers.findClass("com.yandex.music.shared.lyrics.api.e", cl);
            XposedBridge.hookAllConstructors(repository, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Object created = param.thisObject;
                    sMain.post(() -> {
                        sRepository = created;
                        Log.i(TAG, "lyrics repository captured");
                        request();
                    });
                }
            });

            // Track.a is the id and Track.e the duration in ms.
            XposedBridge.hookAllConstructors(XposedHelpers.findClass("ru.yandex.music.data.audio.Track", cl),
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            long duration = XposedHelpers.getLongField(param.thisObject, "e");
                            if (duration <= 0) return;
                            synchronized (sTracks) {
                                Set<Object> same = sTracks.get(duration);
                                if (same == null) {
                                    same = Collections.newSetFromMap(new IdentityHashMap<>());
                                    sTracks.put(duration, same);
                                }
                                if (same.size() < 20) same.add(param.thisObject);
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(firstClass(cl, CONTINUATION_NAMES), "invokeSuspend", Object.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Request waiting;
                    synchronized (sWaiting) {
                        waiting = sWaiting.remove(param.thisObject);
                    }
                    if (waiting == null) return; // the app's own continuation
                    deliver(waiting, param.args[0]);
                    param.setResult(suspended());
                }
            });

            XposedHelpers.findAndHookMethod(MediaSession.class, "setMetadata", MediaMetadata.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    MediaMetadata metadata = (MediaMetadata) param.args[0];
                    if (metadata == null) return;
                    MediaSession session = (MediaSession) param.thisObject;
                    sMain.post(() -> {
                        sSession = session;
                        sMetadata = metadata;
                        request();
                        publish();
                    });
                }
            });

            // Our two keys ride along with whatever extras the app sets.
            XposedHelpers.findAndHookMethod(MediaSession.class, "setExtras", Bundle.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.thisObject != sSession && sSession != null) return;
                    Bundle given = (Bundle) param.args[0];
                    Bundle extras = given == null ? new Bundle() : new Bundle(given);
                    extras.remove(EXTRA_LRC);
                    extras.remove(EXTRA_TRACK);
                    extras.remove(EXTRA_TEXT);
                    sAppExtras = new Bundle(extras);
                    MediaMetadata metadata = sMetadata;
                    if (metadata != null) {
                        String id = trackId(metadata);
                        String lrc = sCache.get(id);
                        String text = sPlain.get(id);
                        if (lrc != null && !lrc.isEmpty()) extras.putString(EXTRA_LRC, lrc);
                        else if (text != null) extras.putString(EXTRA_TEXT, text);
                        extras.putString(EXTRA_TRACK, trackKey(metadata));
                    }
                    param.args[0] = extras;
                }
            });
            Log.i(TAG, "hooked");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook failed: " + t);
        }
    }

    /** Lets the island check that the text belongs to the track it shows. */
    static String trackKey(MediaMetadata metadata) {
        return metadata.getString(MediaMetadata.METADATA_KEY_TITLE) + "\n"
                + metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
    }

    /** Sends the app's extras again; the setExtras hook adds the current track's text. */
    private static void publish() {
        MediaSession session = sSession;
        if (session == null) return;
        try {
            session.setExtras(sAppExtras == null ? new Bundle() : sAppExtras);
        } catch (Throwable t) {
            Log.w(TAG, "could not publish lyrics", t);
        }
    }

    /** Id of the Track with this duration and title; "" if unknown or ambiguous. */
    private static String trackId(MediaMetadata metadata) {
        long duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
        String title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
        synchronized (sTracks) {
            Set<Object> same = sTracks.get(duration);
            if (same == null || title == null) return "";
            Set<String> byTitle = new HashSet<>();
            Set<String> all = new HashSet<>();
            for (Object track : same) {
                try {
                    String id = (String) XposedHelpers.getObjectField(track, "a");
                    all.add(id);
                    for (Field field : track.getClass().getDeclaredFields()) {
                        if (field.getType() != String.class || Modifier.isStatic(field.getModifiers())) continue;
                        field.setAccessible(true);
                        if (title.equals(field.get(track))) byTitle.add(id);
                    }
                } catch (Throwable ignored) {
                }
            }
            Set<String> found = byTitle.isEmpty() ? all : byTitle;
            return found.size() == 1 ? found.iterator().next() : "";
        }
    }

    private static void request() {
        if (sMetadata == null) return;
        String id = trackId(sMetadata);
        if (!id.matches("\\d+")) {
            Log.i(TAG, "track id not found for " + sMetadata.getString(MediaMetadata.METADATA_KEY_TITLE)
                    + " (" + sMetadata.getLong(MediaMetadata.METADATA_KEY_DURATION) + " ms), id=" + id);
            return;
        }
        if (sRepository == null) {
            Log.i(TAG, "track " + id + ": the app has not created its lyrics repository yet");
            return;
        }
        if (sCache.putIfAbsent(id, "") != null) return;
        fetch(new Request(id, sMetadata.getLong(MediaMetadata.METADATA_KEY_DURATION), "LRC"));
    }

    private static void fetch(Request request) {
        String id = request.id;
        try {
            Method fetch = null;
            for (Method m : sRepository.getClass().getDeclaredMethods()) {
                Class<?>[] types = m.getParameterTypes();
                if (types.length == 4 && types[0] == String.class && types[1].isEnum() && types[2] == Long.class) {
                    fetch = m;
                }
            }
            if (fetch == null) throw new NoSuchMethodException("lyrics fetch");
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object format = Enum.valueOf((Class) fetch.getParameterTypes()[1], request.format);

            Object continuation = XposedHelpers.findConstructorBestMatch(
                    firstClass(sLoader, CONTINUATION_NAMES),
                    sRepository.getClass(), fetch.getParameterTypes()[3])
                    .newInstance(sRepository, null);
            XposedHelpers.setObjectField(continuation, "_context", emptyContext());
            // resumeWith() checks that a completion exists before it calls invokeSuspend.
            XposedHelpers.setObjectField(continuation, "completion", unusedCompletion());
            synchronized (sWaiting) {
                sWaiting.put(continuation, request);
            }
            Log.i(TAG, "track " + id + ": asking the app for lyrics, " + request.format);
            Object result = fetch.invoke(sRepository, id, format, request.durationMs, continuation);
            if (result != suspended()) {
                synchronized (sWaiting) {
                    sWaiting.remove(continuation);
                }
                deliver(request, result);
            }
        } catch (Throwable t) {
            Log.w(TAG, "track " + id + ": request failed", t);
        }
    }

    private static Object suspended() {
        return XposedHelpers.getStaticObjectField(firstClass(sLoader, SUSPENDED_NAMES), "a");
    }

    /** Never resumed: our invokeSuspend hook stops the chain. */
    private static Object unusedCompletion() {
        Class<?> type = XposedHelpers.findClass("kotlin.coroutines.Continuation", sLoader);
        return Proxy.newProxyInstance(sLoader, new Class<?>[]{type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "hashCode": return 0;
                case "equals": return proxy == args[0];
                case "toString": return "UnusedCompletion";
                default: return null;
            }
        });
    }

    /** Kotlin's empty coroutine context; the app's own class for it has an obfuscated name. */
    private static Object emptyContext() {
        Class<?> type = XposedHelpers.findClass("kotlin.coroutines.CoroutineContext", sLoader);
        return Proxy.newProxyInstance(sLoader, new Class<?>[]{type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "get": return null;
                case "fold":
                case "plus": return args[0];
                case "minusKey": return proxy;
                case "hashCode": return 0;
                case "equals": return proxy == args[0];
                default: return "EmptyContext";
            }
        });
    }

    /** result is the app's Either: success holds Lyrics, whose field g is the raw file. */
    private static void deliver(Request request, Object result) {
        String text = null;
        try {
            text = (String) XposedHelpers.getObjectField(XposedHelpers.getObjectField(result, "a"), "g");
        } catch (Throwable t) {
            Log.i(TAG, "track " + request.id + ": no " + request.format + " in result " + result);
        }
        if ("LRC".equals(request.format)) {
            int lines = text == null ? 0 : Lrc.parse(text).size();
            if (lines == 0) {
                sMain.post(() -> fetch(new Request(request.id, request.durationMs, "TEXT")));
                return;
            }
            Log.i(TAG, "track " + request.id + ": got " + lines + " synced lines");
            sCache.put(request.id, text);
        } else {
            if (text == null || text.trim().isEmpty()) return;
            Log.i(TAG, "track " + request.id + ": got plain text, " + text.length() + " chars");
            sPlain.put(request.id, text);
        }
        sMain.post(YandexLyricsHook::publish);
    }
}
