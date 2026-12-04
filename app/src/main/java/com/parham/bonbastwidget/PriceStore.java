package com.parham.bonbastwidget;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Last known prices, the up/down direction of each price, the refresh status and user settings.
 * Everything lives in one SharedPreferences file so the widget can render instantly (even offline).
 */
public final class PriceStore {

    public static final String USD = "usd", CAD = "cad", GOLD = "gold";

    private static final String PREFS = "prices";
    private static final String K_PRICES = "prices_json";
    private static final String K_ERROR = "last_error";
    private static final String K_ERROR_AT = "last_error_at";
    private static final String K_LOADING = "loading";
    private static final String K_INTERVAL = "interval_minutes";
    private static final String K_PERSIAN_DIGITS = "persian_digits";

    public static final int DEFAULT_INTERVAL_MINUTES = 1;

    private final SharedPreferences prefs;

    public PriceStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- prices ----

    public Prices prices() {
        return Prices.fromJson(prefs.getString(K_PRICES, null));
    }

    /** Save a successful fetch and update each price's direction (like the ↑/↓ of bonbast's CLI). */
    public synchronized void save(Prices p) {
        Prices old = prices();
        SharedPreferences.Editor e = prefs.edit()
                .putString(K_PRICES, p.toJson())
                .remove(K_ERROR)
                .remove(K_ERROR_AT);
        if (old != null) {
            trend(e, USD, old.usdSell, p.usdSell);
            trend(e, CAD, old.cadSell, p.cadSell);
            trend(e, GOLD, old.goldGram, p.goldGram);
        }
        e.apply();
    }

    private static void trend(SharedPreferences.Editor e, String key, long before, long now) {
        if (before <= 0 || now <= 0 || before == now) return; // keep the previous direction
        e.putInt("dir_" + key, now > before ? 1 : -1);
        e.putLong("delta_" + key, now - before);
    }

    /** +1 went up, -1 went down, 0 unknown. Stays until the price moves again. */
    public int direction(String key) {
        return prefs.getInt("dir_" + key, 0);
    }

    /** Size of the last change in Toman (signed). */
    public long delta(String key) {
        return prefs.getLong("delta_" + key, 0);
    }

    // ---- status ----

    public void setError(String message) {
        prefs.edit().putString(K_ERROR, message).putLong(K_ERROR_AT, System.currentTimeMillis()).apply();
    }

    public String error() {
        return prefs.getString(K_ERROR, null);
    }

    public void setLoading(boolean loading) {
        prefs.edit().putBoolean(K_LOADING, loading).apply();
    }

    public boolean loading() {
        return prefs.getBoolean(K_LOADING, false);
    }

    // ---- settings ----

    public int intervalMinutes() {
        return prefs.getInt(K_INTERVAL, DEFAULT_INTERVAL_MINUTES);
    }

    public void setIntervalMinutes(int minutes) {
        prefs.edit().putInt(K_INTERVAL, minutes).apply();
    }

    public boolean persianDigits() {
        return prefs.getBoolean(K_PERSIAN_DIGITS, true);
    }

    public void setPersianDigits(boolean on) {
        prefs.edit().putBoolean(K_PERSIAN_DIGITS, on).apply();
    }
}
