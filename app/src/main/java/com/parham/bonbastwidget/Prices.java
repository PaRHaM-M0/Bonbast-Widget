package com.parham.bonbastwidget;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One snapshot of every price bonbast.com publishes (see {@link Catalog}). Toman prices are whole
 * numbers; the ounce and bitcoin are US dollars with cents.
 *
 * <p>All catalog prices are kept, not only the ones the widget shows, so choosing another currency
 * in the settings shows its price immediately, without waiting for the next refresh.
 */
public final class Prices {

    /** bonbast key ("usd1", "gol18", ...) → price. Missing or zero means unknown. */
    private final Map<String, Double> values;
    /** bonbast's own timestamp, Tehran time, e.g. "December 04, 2026 18:28". May be empty. */
    public final String lastModified;
    /** When this phone received the prices (System.currentTimeMillis()). */
    public final long fetchedAt;

    public Prices(Map<String, Double> values, String lastModified, long fetchedAt) {
        this.values = Collections.unmodifiableMap(new HashMap<>(values));
        this.lastModified = lastModified == null ? "" : lastModified;
        this.fetchedAt = fetchedAt;
    }

    /** Sell price (the one bonbast lists first), 0 when unknown. */
    public double sell(Catalog.Item item) {
        return value(item.sellKey);
    }

    /** Buy price, 0 when unknown or when the item has a single price. */
    public double buy(Catalog.Item item) {
        return item.buyKey == null ? 0 : value(item.buyKey);
    }

    public boolean has(Catalog.Item item) {
        return sell(item) > 0;
    }

    double value(String key) {
        Double v = values.get(key);
        return v == null ? 0 : v;
    }

    /** Parse the payload of bonbast.com's {@code /json} endpoint. */
    public static Prices fromBonbast(JSONObject data, long now) throws JSONException {
        Map<String, Double> values = read(data);
        boolean any = false;
        for (Catalog.Item item : Catalog.all()) {
            Double sell = values.get(item.sellKey);
            if (sell != null && sell > 0) {
                any = true;
                break;
            }
        }
        if (!any) throw new JSONException("bonbast returned no prices; the website may have changed");
        return new Prices(values, data.optString("last_modified", ""), now);
    }

    private static Map<String, Double> read(JSONObject data) {
        Map<String, Double> values = new HashMap<>();
        for (Catalog.Item item : Catalog.all()) {
            put(values, data, item.sellKey, item.unit);
            if (item.buyKey != null) put(values, data, item.buyKey, item.unit);
        }
        return values;
    }

    private static void put(Map<String, Double> into, JSONObject data, String key, Catalog.Unit unit) {
        double v = number(data, key);
        if (v <= 0) return;
        // Toman prices are whole numbers (gol18 sometimes carries decimals); dollars keep cents.
        into.put(key, unit == Catalog.Unit.TOMAN ? (double) Math.round(v) : Math.round(v * 100) / 100.0);
    }

    /** Lenient number parsing: "299,500", " 26236206.4 ", 0, "" and null are all handled. */
    static double number(JSONObject data, String key) {
        Object value = data.opt(key);
        if (value == null || value == JSONObject.NULL) return 0;
        try {
            double d = Double.parseDouble(value.toString().replace(",", "").trim());
            return d > 0 && !Double.isInfinite(d) ? d : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static final Pattern CLOCK = Pattern.compile("(\\d{1,2}):(\\d{2})");

    /** "HH:mm" of bonbast's last update (Tehran time), or "" if unknown. */
    public String updateClock() {
        Matcher m = CLOCK.matcher(lastModified);
        String found = "";
        while (m.find()) {
            found = (m.group(1).length() == 1 ? "0" : "") + m.group(1) + ":" + m.group(2);
        }
        return found;
    }

    // ---- persistence (SharedPreferences stores it as JSON, in bonbast's own key format) ----

    public String toJson() {
        try {
            JSONObject o = new JSONObject();
            for (Map.Entry<String, Double> e : values.entrySet()) o.put(e.getKey(), e.getValue());
            return o.put("last_modified", lastModified).put("fetched_at", fetchedAt).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Also reads what version 1 stored (usd1/usd2/cad1/cad2/gol18), so an update keeps the prices. */
    public static Prices fromJson(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(json);
            return new Prices(read(o), o.optString("last_modified", ""), o.optLong("fetched_at"));
        } catch (JSONException e) {
            return null;
        }
    }
}
