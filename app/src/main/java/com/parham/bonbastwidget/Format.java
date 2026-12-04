package com.parham.bonbastwidget;

/** Number formatting without locale surprises: grouping is done by hand, digits mapped explicitly. */
public final class Format {

    private static final char[] PERSIAN = {'۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'};
    /** U+066C ARABIC THOUSANDS SEPARATOR, the separator Persian typography uses. */
    private static final char PERSIAN_GROUP = '٬';

    private Format() {
    }

    /** 299500 → "299,500" or "۲۹۹٬۵۰۰". Zero/negative (unknown) → "—". */
    public static String price(long value, boolean persian) {
        if (value <= 0) return "—";
        return group(value, persian);
    }

    /** Signed change, e.g. +200 → "+۲۰۰". */
    public static String delta(long value, boolean persian) {
        if (value == 0) return "";
        return (value > 0 ? "+" : "−") + group(Math.abs(value), persian);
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
