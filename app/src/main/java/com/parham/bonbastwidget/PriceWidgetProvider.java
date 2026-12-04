package com.parham.bonbastwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen widget: US dollar, Canadian dollar and one gram of 18k gold, in Toman. */
public class PriceWidgetProvider extends AppWidgetProvider {

    /** Tap on the refresh icon. */
    public static final String ACTION_REFRESH = "com.parham.bonbastwidget.REFRESH";
    /** The repeating alarm (see {@link UpdateScheduler}). */
    public static final String ACTION_AUTO_REFRESH = "com.parham.bonbastwidget.AUTO_REFRESH";

    private static final int COLOR_UP = 0xFF34D399;
    private static final int COLOR_DOWN = 0xFFF87171;
    private static final int COLOR_FLAT = 0xFF94A3B8;
    private static final int COLOR_ERROR = 0xFFFBBF24;

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action) || ACTION_AUTO_REFRESH.equals(action)) {
            if (!UpdateScheduler.hasWidgets(context)) {
                UpdateScheduler.cancel(context);
                return;
            }
            refreshAsync(context, ACTION_REFRESH.equals(action));
            return;
        }
        super.onReceive(context, intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        // Draw the cached prices immediately, then fetch new ones.
        RemoteViews views = build(context);
        manager.updateAppWidget(appWidgetIds, views);
        UpdateScheduler.schedule(context);
        refreshAsync(context, false);
    }

    @Override
    public void onEnabled(Context context) {
        UpdateScheduler.schedule(context);
    }

    @Override
    public void onDisabled(Context context) {
        UpdateScheduler.cancel(context);
    }

    /** Keeps the receiver alive (goAsync) while the background thread fetches. */
    private void refreshAsync(Context context, boolean manual) {
        final PendingResult pending = goAsync();
        PriceRepository.refresh(context, manual, error -> pending.finish());
    }

    // ------------------------------------------------------------------ rendering

    public static void renderAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, PriceWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        manager.updateAppWidget(ids, build(context));
    }

    static RemoteViews build(Context context) {
        PriceStore store = new PriceStore(context);
        Prices p = store.prices();
        boolean fa = store.persianDigits();
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_prices);

        if (p != null) {
            row(v, store, fa, PriceStore.USD, p.usdSell, R.id.usd_price, R.id.usd_trend);
            row(v, store, fa, PriceStore.CAD, p.cadSell, R.id.cad_price, R.id.cad_trend);
            row(v, store, fa, PriceStore.GOLD, p.goldGram, R.id.gold_price, R.id.gold_trend);
        }

        String clock = p == null ? "" : Format.maybeDigits(p.updateClock(), fa);
        String status;
        int statusColor = COLOR_FLAT;
        if (store.loading()) {
            status = context.getString(R.string.status_loading);
        } else if (store.error() != null) {
            status = "⚠ " + store.error();
            statusColor = COLOR_ERROR;
        } else if (p == null) {
            status = context.getString(R.string.status_empty);
        } else {
            status = clock.isEmpty()
                    ? context.getString(R.string.status_source)
                    : context.getString(R.string.status_updated, clock);
        }
        v.setTextViewText(R.id.status_text, status);
        v.setTextColor(R.id.status_text, statusColor);

        Intent refresh = new Intent(context, PriceWidgetProvider.class).setAction(ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.refresh_button, PendingIntent.getBroadcast(context, 0, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent open = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    private static void row(RemoteViews v, PriceStore store, boolean fa, String key, long price,
                            int priceId, int trendId) {
        v.setTextViewText(priceId, Format.price(price, fa));
        int dir = store.direction(key);
        v.setTextViewText(trendId, dir > 0 ? "▲" : dir < 0 ? "▼" : "•");
        v.setTextColor(trendId, dir > 0 ? COLOR_UP : dir < 0 ? COLOR_DOWN : COLOR_FLAT);
    }
}
