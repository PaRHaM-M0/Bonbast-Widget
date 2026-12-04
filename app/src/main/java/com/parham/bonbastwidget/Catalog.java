package com.parham.bonbastwidget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything bonbast.com publishes, in the order the website lists it, with English and Persian
 * names. Keys, units and quantities follow SamadiPour/bonbast ({@code catalog.py}, MIT):
 * currencies use the suffix "1" for the sell price and "2" for the buy price ({@code usd1},
 * {@code usd2}); coins use their bare code for sell and the suffix "2" for buy
 * ({@code emami1}, {@code emami12}); gold, the ounce and bitcoin have a single price.
 */
public final class Catalog {

    public enum Kind { CURRENCY, GOLD, COIN }

    /** What a price is quoted in: Toman for almost everything, US dollars for ounce and bitcoin. */
    public enum Unit { TOMAN, USD }

    public static final class Item {
        /** Stable id stored in the settings. Never change an existing id. */
        public final String id;
        public final Kind kind;
        public final String sellKey;
        /** Null when bonbast publishes a single price. */
        public final String buyKey;
        public final Unit unit;
        /** bonbast quotes some low-value currencies per 10 or 100 units. */
        public final int quantity;
        /** Decorative emoji shown before the name when there is room. */
        public final String flag;
        /** ISO code for currencies ("USD"); a short English label otherwise. */
        public final String code;

        final String nameEn, nameFa;
        final String labelEn, labelFa;
        final String shortEn, shortFa;
        final String tagEn, tagFa;

        Item(String id, Kind kind, String sellKey, String buyKey, Unit unit, int quantity,
             String flag, String code,
             String nameEn, String labelEn, String shortEn, String tagEn,
             String nameFa, String labelFa, String shortFa, String tagFa) {
            this.id = id;
            this.kind = kind;
            this.sellKey = sellKey;
            this.buyKey = buyKey;
            this.unit = unit;
            this.quantity = quantity;
            this.flag = flag;
            this.code = code;
            this.nameEn = nameEn;
            this.labelEn = labelEn;
            this.shortEn = shortEn;
            this.tagEn = tagEn;
            this.nameFa = nameFa;
            this.labelFa = labelFa;
            this.shortFa = shortFa;
            this.tagFa = tagFa;
        }

        /** Full name for the app screen, e.g. "US Dollar" / "دلار آمریکا", "10 Japanese Yen". */
        public String name(boolean persian) {
            if (quantity <= 1) return persian ? nameFa : nameEn;
            return persian ? Format.digits(String.valueOf(quantity)) + " " + nameFa
                    : quantity + " " + nameEn;
        }

        /** Widget label when there is room: "USD" in English, "دلار آمریکا" in Persian. */
        public String label(boolean persian) {
            return persian ? labelFa : labelEn;
        }

        /** Shorter widget label: "USD" / "دلار". */
        public String shortLabel(boolean persian) {
            return persian ? shortFa : shortEn;
        }

        /** Narrowest widget label: the flag for currencies, a word or two letters otherwise. */
        public String tag(boolean persian) {
            return persian ? tagFa : tagEn;
        }

        public boolean hasBuyPrice() {
            return buyKey != null;
        }
    }

    private static final List<Item> ALL;
    private static final Map<String, Item> BY_ID = new LinkedHashMap<>();

    /** The widget's items on first start: exactly what version 1 showed. */
    public static final List<String> DEFAULT_SELECTION =
            Collections.unmodifiableList(java.util.Arrays.asList("usd", "cad", "gold18"));

    static {
        List<Item> l = new ArrayList<>();
        // ---- currencies (bonbast.com order) ----
        l.add(currency("usd", "🇺🇸", "US Dollar", "دلار آمریکا", "دلار", 1));
        l.add(currency("eur", "🇪🇺", "Euro", "یورو", "یورو", 1));
        l.add(currency("gbp", "🇬🇧", "British Pound", "پوند انگلیس", "پوند", 1));
        l.add(currency("chf", "🇨🇭", "Swiss Franc", "فرانک سوئیس", "فرانک", 1));
        l.add(currency("cad", "🇨🇦", "Canadian Dollar", "دلار کانادا", "کانادا", 1));
        l.add(currency("aud", "🇦🇺", "Australian Dollar", "دلار استرالیا", "استرالیا", 1));
        l.add(currency("sek", "🇸🇪", "Swedish Krona", "کرون سوئد", "سوئد", 1));
        l.add(currency("nok", "🇳🇴", "Norwegian Krone", "کرون نروژ", "نروژ", 1));
        l.add(currency("rub", "🇷🇺", "Russian Ruble", "روبل روسیه", "روبل", 1));
        l.add(currency("thb", "🇹🇭", "Thai Baht", "بات تایلند", "بات", 1));
        l.add(currency("sgd", "🇸🇬", "Singapore Dollar", "دلار سنگاپور", "سنگاپور", 1));
        l.add(currency("hkd", "🇭🇰", "Hong Kong Dollar", "دلار هنگ‌کنگ", "هنگ‌کنگ", 1));
        l.add(currency("azn", "🇦🇿", "Azerbaijani Manat", "منات آذربایجان", "منات", 1));
        l.add(currency("amd", "🇦🇲", "Armenian Dram", "درام ارمنستان", "درام", 10));
        l.add(currency("dkk", "🇩🇰", "Danish Krone", "کرون دانمارک", "دانمارک", 1));
        l.add(currency("aed", "🇦🇪", "UAE Dirham", "درهم امارات", "درهم", 1));
        l.add(currency("jpy", "🇯🇵", "Japanese Yen", "ین ژاپن", "ین", 10));
        l.add(currency("try", "🇹🇷", "Turkish Lira", "لیر ترکیه", "لیر", 1));
        l.add(currency("cny", "🇨🇳", "Chinese Yuan", "یوان چین", "یوان", 1));
        l.add(currency("sar", "🇸🇦", "Saudi Riyal", "ریال عربستان", "عربستان", 1));
        l.add(currency("inr", "🇮🇳", "Indian Rupee", "روپیه هند", "روپیه", 1));
        l.add(currency("myr", "🇲🇾", "Malaysian Ringgit", "رینگیت مالزی", "رینگیت", 1));
        l.add(currency("afn", "🇦🇫", "Afghan Afghani", "افغانی", "افغانی", 1));
        l.add(currency("kwd", "🇰🇼", "Kuwaiti Dinar", "دینار کویت", "کویت", 1));
        l.add(currency("iqd", "🇮🇶", "Iraqi Dinar", "دینار عراق", "عراق", 100));
        l.add(currency("bhd", "🇧🇭", "Bahraini Dinar", "دینار بحرین", "بحرین", 1));
        l.add(currency("omr", "🇴🇲", "Omani Rial", "ریال عمان", "عمان", 1));
        l.add(currency("qar", "🇶🇦", "Qatari Riyal", "ریال قطر", "قطر", 1));
        // ---- gold ----
        l.add(new Item("gold18", Kind.GOLD, "gol18", null, Unit.TOMAN, 1, "🪙", "18K",
                "18K Gold (per gram)", "Gold 18K", "18K", "18K",
                "طلای ۱۸ عیار (هر گرم)", "طلای ۱۸ عیار", "طلا ۱۸", "طلا"));
        l.add(new Item("mithqal", Kind.GOLD, "mithqal", null, Unit.TOMAN, 1, "🪙", "MITHQAL",
                "Gold Mithqal", "Mithqal", "Mithqal", "Mith",
                "مثقال طلا", "مثقال طلا", "مثقال", "مثقال"));
        l.add(new Item("ounce", Kind.GOLD, "ounce", null, Unit.USD, 1, "🪙", "OUNCE",
                "Gold Ounce (USD)", "Ounce", "Ounce", "Oz",
                "انس طلا (دلار)", "انس طلا", "انس", "انس"));
        // ---- coins ----
        l.add(coin("emami", "emami1", "Emami Coin", "Emami", "Emami",
                "سکه امامی", "سکه امامی", "امامی"));
        l.add(coin("azadi", "azadi1", "Bahar Azadi Coin", "Azadi", "Azadi",
                "سکه بهار آزادی", "بهار آزادی", "آزادی"));
        l.add(coin("azadi_half", "azadi1_2", "Half Azadi Coin", "½ Azadi", "½",
                "نیم سکه", "نیم سکه", "نیم"));
        l.add(coin("azadi_quarter", "azadi1_4", "Quarter Azadi Coin", "¼ Azadi", "¼",
                "ربع سکه", "ربع سکه", "ربع"));
        l.add(coin("gerami", "azadi1g", "Gerami Coin (1 g)", "Gerami", "Grm",
                "سکه گرمی", "سکه گرمی", "گرمی"));
        // ---- crypto ----
        l.add(new Item("bitcoin", Kind.GOLD, "bitcoin", null, Unit.USD, 1, "₿", "BTC",
                "Bitcoin (USD)", "Bitcoin", "BTC", "BTC",
                "بیت‌کوین (دلار)", "بیت‌کوین", "بیت‌کوین", "BTC"));

        ALL = Collections.unmodifiableList(l);
        for (Item item : ALL) {
            if (BY_ID.put(item.id, item) != null) throw new IllegalStateException("duplicate " + item.id);
        }
    }

    private Catalog() {
    }

    private static Item currency(String id, String flag, String nameEn, String nameFa,
                                 String shortFa, int quantity) {
        String code = id.toUpperCase(java.util.Locale.ROOT);
        return new Item(id, Kind.CURRENCY, id + "1", id + "2", Unit.TOMAN, quantity, flag, code,
                nameEn, code, code, flag,
                nameFa, nameFa, shortFa, flag);
    }

    private static Item coin(String id, String key, String nameEn, String labelEn, String tagEn,
                             String nameFa, String labelFa, String shortFa) {
        return new Item(id, Kind.COIN, key, key + "2", Unit.TOMAN, 1, "🪙",
                labelEn.toUpperCase(java.util.Locale.ROOT),
                nameEn, labelEn, tagEn, tagEn,
                nameFa, labelFa, shortFa, shortFa);
    }

    public static List<Item> all() {
        return ALL;
    }

    /** Null for unknown ids (e.g. settings written by a newer version). */
    public static Item get(String id) {
        return BY_ID.get(id);
    }
}
