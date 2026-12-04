package com.parham.bonbastwidget;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * User settings. Stored in the same SharedPreferences file as version 1 used, so its interval and
 * digit settings carry over. The pure {@code normalize*}/{@code parse*} helpers are unit tested.
 */
public final class Settings {

    /** How many items the widget can show. */
    public static final int MAX_ITEMS = 10;

    /** Widget refresh intervals offered, in minutes: 15 min, 30 min, 1, 2, 4, 12 and 24 hours. */
    public static final int[] INTERVALS = {15, 30, 60, 120, 240, 720, 1440};
    public static final int DEFAULT_INTERVAL = 15;

    /** Widget text sizes: small, default, large, extra large, huge. */
    public static final float[] TEXT_SCALES = {0.85f, 1f, 1.15f, 1.3f, 1.5f};
    public static final int DEFAULT_TEXT_SCALE = 1;

    public static final String LANG_FA = "fa", LANG_EN = "en", LANG_SYSTEM = "system";
    public static final String[] LANGUAGES = {LANG_FA, LANG_EN, LANG_SYSTEM};

    static final String PREFS = "prices";
    private static final String K_LANGUAGE = "language";
    private static final String K_ITEMS = "widget_items";
    private static final String K_TEXT_SCALE = "text_scale_index";
    private static final String K_INTERVAL = "interval_minutes";
    private static final String K_PERSIAN_DIGITS = "persian_digits";

    private final SharedPreferences prefs;

    public Settings(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- language ----

    public String language() {
        return normalizeLanguage(prefs.getString(K_LANGUAGE, null));
    }

    public void setLanguage(String language) {
        prefs.edit().putString(K_LANGUAGE, normalizeLanguage(language)).apply();
    }

    static String normalizeLanguage(String value) {
        for (String l : LANGUAGES) if (l.equals(value)) return l;
        return LANG_FA; // version 1 was Persian only
    }

    // ---- widget items ----

    /** Selected item ids, in display order. Never empty, at most {@link #MAX_ITEMS}. */
    public List<String> itemIds() {
        return parseItems(prefs.getString(K_ITEMS, null));
    }

    public List<Catalog.Item> items() {
        List<Catalog.Item> list = new ArrayList<>();
        for (String id : itemIds()) list.add(Catalog.get(id));
        return list;
    }

    public void setItemIds(List<String> ids) {
        prefs.edit().putString(K_ITEMS, joinItems(ids)).apply();
    }

    /** Known ids only, no duplicates, capped at {@link #MAX_ITEMS}; falls back to the defaults. */
    static List<String> parseItems(String csv) {
        Set<String> ids = new LinkedHashSet<>();
        if (csv != null) {
            for (String raw : csv.split(",")) {
                String id = raw.trim();
                if (Catalog.get(id) != null && ids.size() < MAX_ITEMS) ids.add(id);
            }
        }
        if (ids.isEmpty()) return Catalog.DEFAULT_SELECTION;
        return Collections.unmodifiableList(new ArrayList<>(ids));
    }

    static String joinItems(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String id : parseItems(String.join(",", ids))) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        return sb.toString();
    }

    // ---- text size ----

    public int textScaleIndex() {
        return normalizeTextScale(prefs.getInt(K_TEXT_SCALE, DEFAULT_TEXT_SCALE));
    }

    public float textScale() {
        return TEXT_SCALES[textScaleIndex()];
    }

    public void setTextScaleIndex(int index) {
        prefs.edit().putInt(K_TEXT_SCALE, normalizeTextScale(index)).apply();
    }

    static int normalizeTextScale(int index) {
        return index >= 0 && index < TEXT_SCALES.length ? index : DEFAULT_TEXT_SCALE;
    }

    // ---- refresh interval ----

    public int intervalMinutes() {
        return normalizeInterval(prefs.getInt(K_INTERVAL, DEFAULT_INTERVAL));
    }

    public void setIntervalMinutes(int minutes) {
        prefs.edit().putInt(K_INTERVAL, normalizeInterval(minutes)).apply();
    }

    /**
     * Snap any stored value to an offered interval: the smallest one that is not shorter.
     * Version 1 offered 1, 5, 15 and 30 minutes; 1 and 5 become 15.
     */
    static int normalizeInterval(int minutes) {
        for (int option : INTERVALS) if (minutes <= option) return option;
        return INTERVALS[INTERVALS.length - 1];
    }

    // ---- digits ----

    public boolean persianDigits() {
        return prefs.getBoolean(K_PERSIAN_DIGITS, true);
    }

    public void setPersianDigits(boolean on) {
        prefs.edit().putBoolean(K_PERSIAN_DIGITS, on).apply();
    }
}
