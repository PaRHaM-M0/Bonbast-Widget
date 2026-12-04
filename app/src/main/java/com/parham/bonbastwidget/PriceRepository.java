package com.parham.bonbastwidget;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs refreshes one at a time on a background thread and keeps widgets + store in sync. */
public final class PriceRepository {

    public enum Mode {
        /** The user tapped refresh: always fetch (except a double tap). */
        MANUAL,
        /** The repeating alarm or the open app: fetch unless another refresh just happened. */
        LIVE,
        /** Widget added, phone rebooted, app updated: fetch only if the prices are older than the interval. */
        IF_STALE
    }

    public interface Callback {
        /** Called on the main thread. {@code errorCode} is null on success (see PriceStore.ERROR_*). */
        void onDone(String errorCode);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private PriceRepository() {
    }

    /** How old the prices may be before {@code mode} fetches new ones. */
    static long maxAgeMs(Mode mode, int intervalMinutes) {
        switch (mode) {
            case MANUAL:
                return 2_000;
            case LIVE:
                return 10_000; // bonbast itself updates about every 30 seconds
            default:
                return intervalMinutes * 60_000L - 30_000; // alarms are inexact by a few seconds
        }
    }

    /**
     * Fetch fresh prices if needed, store them, redraw every widget. {@code done} runs on the main
     * thread (may be null). Safe to call from a BroadcastReceiver together with goAsync().
     */
    public static void refresh(Context context, Mode mode, Callback done) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            PriceStore store = new PriceStore(app);
            String error = null;
            Prices last = store.prices();
            long age = last == null ? Long.MAX_VALUE : System.currentTimeMillis() - last.fetchedAt;
            if (age < 0) age = Long.MAX_VALUE; // clock moved backwards
            if (age >= maxAgeMs(mode, new Settings(app).intervalMinutes())) {
                store.setLoading(true);
                PriceWidgetProvider.renderAll(app);
                try {
                    store.save(BonbastClient.fetch(app));
                } catch (IOException | RuntimeException e) {
                    error = classify(e);
                    store.setError(error);
                } finally {
                    store.setLoading(false);
                }
            }
            PriceWidgetProvider.renderAll(app);
            if (done != null) {
                final String result = error;
                MAIN.post(() -> done.onDone(result));
            }
        });
    }

    static String classify(Exception e) {
        if (e instanceof UnknownHostException) return PriceStore.ERROR_OFFLINE;
        if (e instanceof SocketTimeoutException) return PriceStore.ERROR_TIMEOUT;
        String m = e.getMessage();
        if (m != null && m.contains("HTTP 403")) return PriceStore.ERROR_BLOCKED;
        if (m != null && m.contains("HTTP")) return PriceStore.ERROR_SERVER;
        return PriceStore.ERROR_OTHER;
    }
}
