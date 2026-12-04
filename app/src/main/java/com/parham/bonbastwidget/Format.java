package com.parham.bonbastwidget;

import java.util.Locale;

/** Number formatting without locale surprises: grouping is done by hand, digits mapped explicitly. */
public final class Format {

    private static final char[] PERSIAN = {'۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'};
    /** U+066C ARABIC THOUSANDS SEPARATOR, the separator Persian typography uses. */
    private static final char PERSIAN_GROUP = '٬';
    /** U+066B ARABIC DECIMAL SEPARATOR. */
    private static final char PERSIAN_DECIMAL = '٫';

    public static final String UNKNOWN = "—";

    private Format() {
    }

    /** 299500 → "299,500" or "۲۹۹٬۵۰۰". Zero/negative (unknown) → "—". */
    public static String price(long value, boolean persian) {
        if (value <= 0) return UNKNOWN;
        return group(value, persian);
    }

    /** Full price in its unit: Toman as a whole number, dollars as "$4,140.61" (cents below $10k). */
    public static String money(double value, Catalog.Unit unit, boolean persian) {
        if (!(value > 0)) return UNKNOWN;
        if (unit == Catalog.Unit.USD) {
            return "$" + (value < 10_000 ? decimal(value, 2, persian) : group(Math.round(value), persian));
        }
        return group(Math.round(value), persian);
    }

    /**
     * Short form for narrow widgets: millions of Toman get an "M" (Persian: "م" for میلیون),
     * dollars from 10,000 get a "K". Smaller values are already short and stay exact.
     * 26402419 → "26.4M" / "۲۶٫۴م", 1250000000 → "1,250M", 85301 $ → "$85.3K".
     */
    public static String compact(double value, Catalog.Unit unit, boolean persianDigits,
                                 boolean persianLabels) {
        if (!(value > 0)) return UNKNOWN;
        if (unit == Catalog.Unit.USD) {
            if (value < 10_000) return money(value, unit, persianDigits);
            return "$" + scaled(value / 1_000, persianDigits) + "K";
        }
        if (value < 1_000_000) return money(value, unit, persianDigits);
        return scaled(value / 1_000_000, persianDigits) + (persianLabels ? "م" : "M");
    }

    /** 3 significant digits, trailing zeros dropped: 1.25, 26.4, 264, 1,250. */
    static String scaled(double x, boolean persian) {
        int decimals = x < 10 ? 2 : x < 100 ? 1 : 0;
        if (decimals == 0) return group(Math.round(x), persian);
        String s = String.format(Locale.US, "%." + decimals + "f", x);
        // Rounding may carry into a new digit (9.999 → "10.00"); that is still correct.
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return persian ? digits(s.replace('.', PERSIAN_DECIMAL)) : s;
    }

    /** Grouped number with a fixed number of decimals: 4140.6 → "4,140.60". */
    static String decimal(double value, int decimals, boolean persian) {
        String fixed = String.format(Locale.US, "%." + decimals + "f", value);
        int dot = fixed.indexOf('.');
        String whole = group(Long.parseLong(dot < 0 ? fixed : fixed.substring(0, dot)), persian);
        if (dot < 0) return whole;
        String frac = fixed.substring(dot + 1);
        return whole + (persian ? PERSIAN_DECIMAL + digits(frac) : "." + frac);
    }

    /** Signed change, e.g. +200 → "+۲۰۰". */
    public static String delta(long value, boolean persian) {
        if (value == 0) return "";
        return (value > 0 ? "+" : "−") + group(Math.abs(value), persian);
    }

    /** Signed change in an item's unit. */
    public static String delta(double value, Catalog.Unit unit, boolean persian) {
        if (value == 0) return "";
        String sign = value > 0 ? "+" : "−";
        double abs = Math.abs(value);
        if (unit == Catalog.Unit.USD) {
            return sign + "$" + (abs < 10_000 ? decimal(abs, 2, persian) : group(Math.round(abs), persian));
        }
        return sign + group(Math.round(abs), persian);
    }

    static String group(long value, boolean persian) {
        String raw = Long.toString(value);
        StringBuilder sb = new StringBuilder(raw.length() + raw.length() / 3);
        int lead = raw.length() % 3;
        for (int i = 0; i < raw.length(); i++) {
            if (i > 0 && (i - lead) % 3 == 0) sb.append(persian ? PERSIAN_GROUP : ',');
            sb.append(raw.charAt(i));
        }
        return persian ? digits(sb.toString()) : sb.toString();
    }

    /** Replace ASCII digits with Persian digits. */
    public static String digits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? PERSIAN[c - '0'] : c);
        }
        return sb.toString();
    }

    public static String maybeDigits(String s, boolean persian) {
        return persian ? digits(s) : s;
    }
}
