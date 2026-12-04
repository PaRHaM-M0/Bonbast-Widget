package com.parham.bonbastwidget;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Last known prices, the up/down direction of each price and the refresh status. Everything lives
 * in one SharedPreferences file so the widget can render instantly (even offline).
 */
public final class PriceStore {

    /** Why the last refresh failed. Stored as a code so it can be shown in either language. */
    public static final String ERROR_OFFLINE = "offline", ERROR_TIMEOUT = "timeout",
            ERROR_BLOCKED = "blocked", ERROR_SERVER = "server", ERROR_OTHER = "other";

    private static final String K_PRICES = "prices_json";
    private static final String K_ERROR = "last_error_code";
    private static final String K_ERROR_AT = "last_error_at";
    private static final String K_LOADING_AT = "loading_since";
    /** Version 1 stored a Persian sentence here; drop it so it is never shown in English. */
    private static final String K_LEGACY_ERROR = "last_error";

    private final SharedPreferences prefs;

    public PriceStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(Settings.PREFS, Context.MODE_PRIVATE);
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
                .remove(K_ERROR_AT)
                .remove(K_LEGACY_ERROR);
        if (old != null) {
            for (Catalog.Item item : Catalog.all()) trend(e, item.id, old.sell(item), p.sell(item));
        }
        e.apply();
    }

    private static void trend(SharedPreferences.Editor e, String id, double before, double now) {
        if (before <= 0 || now <= 0 || before == now) return; // keep the previous direction
        e.putInt("dir_" + id, now > before ? 1 : -1);
        e.putFloat("change_" + id, (float) (now - before));
    }

    /** +1 went up, -1 went down, 0 unknown. Stays until the price moves again. */
    public int direction(Catalog.Item item) {
        return prefs.getInt("dir_" + item.id, 0);
    }

    /** Size of the last change in the item's unit (signed). */
    public double change(Catalog.Item item) {
        return prefs.getFloat("change_" + item.id, 0f);
    }

    // ---- status ----

    public void setError(String code) {
        prefs.edit().putString(K_ERROR, code).putLong(K_ERROR_AT, System.currentTimeMillis()).apply();
    }

    /** One of the ERROR_* codes, or null after a successful refresh. */
    public String error() {
        return prefs.getString(K_ERROR, null);
    }

    public void setLoading(boolean loading) {
        prefs.edit().putLong(K_LOADING_AT, loading ? System.currentTimeMillis() : 0).apply();
    }

    /** True while a refresh runs. Expires after a minute in case the process died mid-refresh. */
    public boolean loading() {
        long since = System.currentTimeMillis() - prefs.getLong(K_LOADING_AT, 0);
        return since >= 0 && since < 60_000;
    }

    /** Localized text for an error code. {@code shortForm} is for narrow widgets. */
    public static String errorText(Context localized, String code, boolean shortForm) {
        int id;
        switch (code) {
            case ERROR_OFFLINE:
                id = shortForm ? R.string.error_offline_short : R.string.error_offline;
                break;
            case ERROR_TIMEOUT:
                id = shortForm ? R.string.error_timeout_short : R.string.error_timeout;
                break;
            case ERROR_BLOCKED:
                id = shortForm ? R.string.error_blocked_short : R.string.error_blocked;
                break;
            case ERROR_SERVER:
                id = shortForm ? R.string.error_server_short : R.string.error_server;
                break;
            default:
                id = shortForm ? R.string.error_other_short : R.string.error_other;
        }
        return localized.getString(id);
    }
}
