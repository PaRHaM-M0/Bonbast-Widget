package com.parham.bonbastwidget;

import java.util.List;

/**
 * Decides how the widget fills a given size: how many rows and columns, which label form, whether
 * prices must be shortened, and whether there is room for the status line.
 *
 * <p>Pure Java (text is measured through {@link Measurer}) so it is unit tested without a device.
 * Rules, in priority order:
 * <ol>
 *   <li>Show as many of the selected items as possible, in the user's order.</li>
 *   <li>Show exact prices; shorten them ("26.4M") only when a row has no room otherwise.</li>
 *   <li>Use the longest label that fits: flag + name → name → short name → flag/tag.</li>
 *   <li>When even the shortest inline row does not fit (1×1, 1×N), put the label above the price.</li>
 *   <li>The chosen text size is kept; it is reduced by at most 15% and only if more items fit.</li>
 * </ol>
 */
public final class WidgetPlanner {

    public enum Label { FLAG_AND_NAME, NAME, SHORT, TAG }

    /** The texts of one item in every form the planner may pick. */
    public static final class Row {
        public final String flag, name, shortName, tag, price, priceCompact;

        public Row(String flag, String name, String shortName, String tag, String price, String priceCompact) {
            this.flag = flag == null ? "" : flag;
            this.name = name;
            this.shortName = shortName;
            this.tag = tag;
            this.price = price;
            this.priceCompact = priceCompact;
        }

        public String label(Label mode) {
            switch (mode) {
                case FLAG_AND_NAME:
                case NAME:
                    return name;
                case SHORT:
                    return shortName;
                default:
                    return tag;
            }
        }
    }

    /** Text metrics in dp for a size in sp (the system font scale included). */
    public interface Measurer {
        float width(String text, float sp, boolean medium);

        float lineHeight(float sp);
    }

    public static final class Plan {
        public int columns = 1, rowsPerColumn = 1, visible;
        public boolean stacked, compact, footer, narrowFooter;
        public Label label = Label.TAG;
        public float priceSp, labelSp, trendSp, statusSp;
        public int padH, padV;
        /** Column width, widest label of the chosen form and trend-arrow width, in dp. */
        float columnWidth, labelWidth, trendWidth;

        @Override
        public String toString() {
            return "Plan{" + visible + " items, " + columns + "×" + rowsPerColumn
                    + (stacked ? " stacked" : " inline") + ", " + label
                    + (compact ? ", compact" : "") + (footer ? ", footer" : "") + "}";
        }
    }

    // Base text sizes at text scale 1.0, in sp.
    static final float PRICE_SP = 15f, LABEL_SP = 12f, TREND_SP = 9f, STATUS_SP = 10.5f;
    static final float COLUMN_GAP = 10f, CELL_GAP = 5f, FLAG_GAP = 4f, ROW_SPACING = 3f;
    static final float FOOTER_ICON = 22f, FOOTER_GAP = 3f;
    /** Below this height the status line is dropped and the widget is all prices. */
    static final float FOOTER_MIN_HEIGHT = 90f;
    /** Launchers use slightly different fonts; keep a margin so nothing gets cut. */
    static final float SAFETY = 1.05f;
    /** Text-size factors tried, in order, when not every item fits at the chosen size. */
    static final float[] FIT_STEPS = {1f, 0.92f, 0.85f};
    static final float MIN_PRICE_SP = 8f;
    static final int MAX_COLUMNS = 3;

    private WidgetPlanner() {
    }

    /**
     * @param width   widget width in dp
     * @param height  widget height in dp
     * @param rows    every selected item, in display order
     * @param scale   user text scale (Settings.TEXT_SCALES)
     * @param persian Persian labels need taller lines (Naskh-style glyphs)
     */
    public static Plan plan(float width, float height, List<Row> rows, float scale, boolean persian,
                            Measurer m) {
        // Shrink the text a little (never below 85% of the chosen size) only if that shows more items.
        Plan best = null;
        for (float fit : FIT_STEPS) {
            Plan p = planAt(width, height, rows, scale * fit, persian, m);
            if (best == null || p.visible > best.visible) best = p;
            if (best.visible == rows.size()) break;
        }
        return best;
    }

    private static Plan planAt(float width, float height, List<Row> rows, float scale, boolean persian,
                               Measurer m) {
        Plan p = new Plan();
        p.priceSp = PRICE_SP * scale;
        p.labelSp = LABEL_SP * scale;
        p.trendSp = TREND_SP * scale;
        p.statusSp = Math.min(STATUS_SP * scale, 13f);
        p.padH = width < 150 ? 8 : 12;
        p.padV = height < 80 ? 6 : 9;
        float innerW = Math.max(1, width - 2 * p.padH);
        float innerH = Math.max(1, height - 2 * p.padV);

        float labelLine = m.lineHeight(p.labelSp) * (persian ? 1.25f : 1f);
        float rowInline = Math.max(m.lineHeight(p.priceSp), labelLine) + ROW_SPACING;
        float rowStacked = labelLine + m.lineHeight(p.priceSp) + ROW_SPACING;
        float footerH = Math.max(FOOTER_ICON, m.lineHeight(p.statusSp) * (persian ? 1.2f : 1f)) + FOOTER_GAP;

        p.footer = height >= FOOTER_MIN_HEIGHT && innerH - footerH >= rowInline;
        p.narrowFooter = width < 160;
        float area = innerH - (p.footer ? footerH : 0);

        int n = rows.size();
        if (n == 0) return p;
        float trendW = m.width("▲", p.trendSp, false) + 3;

        // Inline rows: the fewest columns that show everything, otherwise the most items.
        int rowsPer = Math.max(1, (int) (area / rowInline));
        boolean found = false;
        for (int cols = 1; cols <= MAX_COLUMNS; cols++) {
            if (cols > 1 && rowsPer * (cols - 1) >= n) break; // fewer columns already showed all
            float colW = (innerW - COLUMN_GAP * (cols - 1)) / cols;
            int visible = Math.min(n, rowsPer * cols);
            if (found && visible <= p.visible) break;
            if (!chooseInline(rows.subList(0, visible), colW, trendW, p, m)) break; // narrower won't fit either
            found = true;
            p.columns = cols;
            p.rowsPerColumn = (int) Math.ceil(visible / (double) cols);
            p.visible = visible;
            if (visible == n) break;
        }
        if (found) return p;

        // Stacked rows: label line above the price line, one column.
        p.stacked = true;
        p.columns = 1;
        p.rowsPerColumn = Math.min(n, Math.max(1, (int) (area / rowStacked)));
        p.visible = p.rowsPerColumn;
        List<Row> shown = rows.subList(0, p.visible);
        p.compact = maxWidth(shown, true, p.priceSp, m) * SAFETY + trendW > innerW;
        // Still too wide (1×1 on a small grid): shrink the price until it fits.
        float widest = maxWidth(shown, !p.compact, p.priceSp, m) * SAFETY;
        if (widest + trendW > innerW) {
            p.priceSp = Math.max(MIN_PRICE_SP, p.priceSp * Math.max(0, innerW - trendW) / widest);
        }
        p.columnWidth = innerW;
        p.labelWidth = 0; // the label has its own line
        p.trendWidth = trendW;
        p.label = Label.TAG;
        for (Label mode : new Label[]{Label.FLAG_AND_NAME, Label.NAME, Label.SHORT}) {
            if (labelWidth(shown, mode, p.labelSp, m) * SAFETY <= innerW) {
                p.label = mode;
                break;
            }
        }
        return p;
    }

    /**
     * When the plan shortens prices, only the rows that need it get the short form: a dollar price
     * stays exact next to a shortened gold price.
     */
    public static boolean compactFor(Plan p, Row row, Measurer m) {
        if (!p.compact) return false;
        float full = m.width(row.price, p.priceSp, true) * SAFETY + p.trendWidth;
        float gap = p.stacked ? 0 : CELL_GAP;
        return p.labelWidth + gap + full > p.columnWidth;
    }

    /** Picks price form and label form for inline rows of width {@code colW}; false if nothing fits. */
    private static boolean chooseInline(List<Row> rows, float colW, float trendW, Plan p, Measurer m) {
        for (boolean compact : new boolean[]{false, true}) {
            float priceW = maxWidth(rows, !compact, p.priceSp, m) * SAFETY + trendW;
            for (Label mode : Label.values()) {
                float labelW = labelWidth(rows, mode, p.labelSp, m) * SAFETY;
                if (labelW + CELL_GAP + priceW <= colW) {
                    p.compact = compact;
                    p.label = mode;
                    p.columnWidth = colW;
                    p.labelWidth = labelW;
                    p.trendWidth = trendW;
                    return true;
                }
            }
        }
        return false;
    }

    private static float labelWidth(List<Row> rows, Label mode, float sp, Measurer m) {
        float max = 0;
        for (Row r : rows) {
            float w = m.width(r.label(mode), sp, false);
            if (mode == Label.FLAG_AND_NAME && !r.flag.isEmpty()) w += m.width(r.flag, sp, false) + FLAG_GAP;
            max = Math.max(max, w);
        }
        return max;
    }

    /** Widest price; {@code full} picks exact vs compact form. */
    private static float maxWidth(List<Row> rows, boolean full, float sp, Measurer m) {
        float max = 0;
        for (Row r : rows) max = Math.max(max, m.width(full ? r.price : r.priceCompact, sp, true));
        return max;
    }
}
