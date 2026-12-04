package com.parham.bonbastwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/**
 * Refreshes the widget every 15 minutes … 24 hours (see {@link Settings#INTERVALS}).
 *
 * <p>The widget framework's own {@code updatePeriodMillis} wakes the phone and cannot be changed
 * at runtime, so it is disabled (0) and a repeating <b>non-wakeup</b> alarm
 * ({@link AlarmManager#ELAPSED_REALTIME}) is used instead. Such an alarm never wakes a sleeping
 * phone: while the screen is off nothing runs, and as soon as the phone wakes up an overdue alarm
 * fires and the prices refresh. No exact-alarm permission is needed.
 */
public final class UpdateScheduler {

    private UpdateScheduler() {
    }

    public static boolean hasWidgets(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, PriceWidgetProvider.class));
        return ids != null && ids.length > 0;
    }

    /** Arm (or re-arm with a new interval) the alarm if at least one widget exists; else cancel. */
    public static void schedule(Context context) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        if (alarms == null) return;
        PendingIntent pi = pendingIntent(context);
        alarms.cancel(pi);
        if (!hasWidgets(context)) return;
        long interval = new Settings(context).intervalMinutes() * 60_000L;
        alarms.setInexactRepeating(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + interval, interval, pi);
    }

    public static void cancel(Context context) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        if (alarms != null) alarms.cancel(pendingIntent(context));
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, PriceWidgetProvider.class)
                .setAction(PriceWidgetProvider.ACTION_AUTO_REFRESH);
        return PendingIntent.getBroadcast(context, 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
