package com.parham.bonbastwidget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** Home-screen widget: up to ten chosen prices from bonbast.com. Drawing is in {@link WidgetRenderer}. */
public class PriceWidgetProvider extends AppWidgetProvider {

    /** Tap on the refresh icon. */
    public static final String ACTION_REFRESH = "com.parham.bonbastwidget.REFRESH";
    /** The repeating alarm (see {@link UpdateScheduler}). */
    public static final String ACTION_AUTO_REFRESH = "com.parham.bonbastwidget.AUTO_REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action) || ACTION_AUTO_REFRESH.equals(action)) {
            if (!UpdateScheduler.hasWidgets(context)) {
                UpdateScheduler.cancel(context);
                return;
            }
            refreshAsync(context, ACTION_REFRESH.equals(action)
                    ? PriceRepository.Mode.MANUAL : PriceRepository.Mode.LIVE);
            return;
        }
        super.onReceive(context, intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        // Draw the cached prices immediately, then fetch new ones if they are out of date.
        WidgetRenderer.updateAll(context);
        UpdateScheduler.schedule(context);
        refreshAsync(context, PriceRepository.Mode.IF_STALE);
    }

    /** Called after every resize: redraw this widget for its new size. */
    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int appWidgetId,
                                          Bundle newOptions) {
        WidgetRenderer.update(context, manager, appWidgetId, newOptions);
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
    private void refreshAsync(Context context, PriceRepository.Mode mode) {
        final PendingResult pending = goAsync();
        PriceRepository.refresh(context, mode, error -> pending.finish());
    }

    public static void renderAll(Context context) {
        WidgetRenderer.updateAll(context);
    }
}
