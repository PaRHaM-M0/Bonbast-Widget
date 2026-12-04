package com.parham.bonbastwidget;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One snapshot of the prices the widget shows. All prices are in Toman (1 Toman = 10 Rials).
 *
 * <p>bonbast.com's {@code /json} endpoint uses flat keys: a currency code with suffix "1" is the
 * sell price and suffix "2" is the buy price (e.g. {@code usd1}, {@code usd2}). Gold has a single
 * price: {@code gol18} is one gram of 18 karat gold. (Same mapping as SamadiPour/bonbast.)
 */
public final class Prices {

    /** A value of 0 means "unknown"; bonbast itself uses 0 or blanks for missing prices. */
    public final long usdSell, usdBuy, cadSell, cadBuy, goldGram;
    /** bonbast's own timestamp, Tehran time, e.g. "December 04, 2026 18:28". May be empty. */
    public final String lastModified;
    /** When this phone received the prices (System.currentTimeMillis()). */
    public final long fetchedAt;

    public Prices(long usdSell, long usdBuy, long cadSell, long cadBuy, long goldGram,
                  String lastModified, long fetchedAt) {
        this.usdSell = usdSell;
        this.usdBuy = usdBuy;
        this.cadSell = cadSell;
        this.cadBuy = cadBuy;
        this.goldGram = goldGram;
        this.lastModified = lastModified == null ? "" : lastModified;
        this.fetchedAt = fetchedAt;
    }

    /** Parse the payload of bonbast.com's {@code /json} endpoint. */
    public static Prices fromBonbast(JSONObject data, long now) throws JSONException {
        Prices p = new Prices(
                number(data, "usd1"), number(data, "usd2"),
                number(data, "cad1"), number(data, "cad2"),
                number(data, "gol18"),
                data.optString("last_modified", ""),
                now);
        if (p.usdSell == 0 && p.cadSell == 0 && p.goldGram == 0) {
            throw new JSONException("bonbast returned no prices; the website may have changed");
        }
        return p;
    }

    static long number(JSONObject data, String key) {
        Object value = data.opt(key);
        if (value == null || value == JSONObject.NULL) return 0;
        try {
            double d = Double.parseDouble(value.toString().replace(",", "").trim());
            return d > 0 ? Math.round(d) : 0;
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

    // ---- persistence (SharedPreferences stores it as JSON) ----

    public String toJson() {
        try {
            return new JSONObject()
                    .put("usd1", usdSell).put("usd2", usdBuy)
                    .put("cad1", cadSell).put("cad2", cadBuy)
                    .put("gol18", goldGram)
                    .put("last_modified", lastModified)
                    .put("fetched_at", fetchedAt)
                    .toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Prices fromJson(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(json);
            return new Prices(o.optLong("usd1"), o.optLong("usd2"), o.optLong("cad1"),
                    o.optLong("cad2"), o.optLong("gol18"), o.optString("last_modified", ""),
                    o.optLong("fetched_at"));
        } catch (JSONException e) {
            return null;
        }
    }
}
