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

    public interface Callback {
        /** Called on the main thread. {@code error} is null on success. */
        void onDone(String error);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Requests that arrive this soon after a successful fetch reuse it (bonbast updates ~30 s). */
    private static final long DEDUP_MS = 10_000;

    private PriceRepository() {
    }

    /**
     * Fetch fresh prices, store them, redraw every widget. {@code done} runs on the main thread
     * (may be null). Safe to call from a BroadcastReceiver together with goAsync().
     */
    public static void refresh(Context context, boolean force, Callback done) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            PriceStore store = new PriceStore(app);
            String error = null;
            Prices last = store.prices();
            long age = last == null ? Long.MAX_VALUE : System.currentTimeMillis() - last.fetchedAt;
            if (age < 0) age = Long.MAX_VALUE; // clock moved backwards
            // A manual tap always refreshes (unless it is a double tap); automatic triggers dedupe.
            boolean recentEnough = age < (force ? 2_000 : DEDUP_MS);
            if (!recentEnough) {
                store.setLoading(true);
                PriceWidgetProvider.renderAll(app);
                try {
                    store.save(BonbastClient.fetch(app));
                } catch (IOException | RuntimeException e) {
                    error = describe(e);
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

    private static String describe(Exception e) {
        if (e instanceof UnknownHostException) return "اینترنت در دسترس نیست";
        if (e instanceof SocketTimeoutException) return "پاسخی از بن‌بست نیامد";
        String m = e.getMessage();
        if (m != null && m.contains("HTTP 403")) return "بن‌بست دسترسی را بست (شاید VPN لازم باشد)";
        if (m != null && m.contains("HTTP")) return "خطای سرور بن‌بست";
        return "خطا در دریافت قیمت";
    }
}
