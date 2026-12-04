package com.parham.bonbastwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Layout decisions for typical launcher sizes (dp). Text is measured with Roboto-like metrics:
 * digits ≈ 0.56 em, letters ≈ 0.6 em, flag emoji ≈ 1.2 em, line height ≈ 1.32 em.
 */
public class WidgetPlannerTest {

    static final WidgetPlanner.Measurer ROBOTO = new WidgetPlanner.Measurer() {
        @Override
        public float width(String text, float sp, boolean medium) {
            float em = 0;
            for (int i = 0; i < text.length(); ) {
                int cp = text.codePointAt(i);
                i += Character.charCount(cp);
                if (cp >= 0x1F1E6 && cp <= 0x1F1FF) em += 0.6f;      // half of a flag pair
                else if (cp > 0xFFFF) em += 1.2f;                    // other emoji
                else if (Character.isDigit(cp)) em += 0.56f;
                else if (cp == ',' || cp == '.' || cp == '٬' || cp == '٫' || cp == ' ') em += 0.28f;
                else em += 0.6f;
            }
            return em * sp * (medium ? 1.03f : 1f);
        }

        @Override
        public float lineHeight(float sp) {
            return sp * 1.32f;
        }
    };

    static List<WidgetPlanner.Row> rows(boolean persian, String... ids) throws Exception {
        Prices p = ParsingTest.fixture(0);
        List<WidgetPlanner.Row> rows = new ArrayList<>();
        for (String id : ids) {
            Catalog.Item item = Catalog.get(id);
            double sell = p.sell(item);
            rows.add(new WidgetPlanner.Row(item.flag, item.label(persian), item.shortLabel(persian),
                    item.tag(persian), Format.money(sell, item.unit, persian),
                    Format.compact(sell, item.unit, persian, persian)));
        }
        return rows;
    }

    static final String[] TEN = {"usd", "cad", "gold18", "eur", "gbp", "aed", "try", "emami", "azadi", "ounce"};

    static WidgetPlanner.Plan plan(float w, float h, List<WidgetPlanner.Row> rows, float scale, boolean fa) {
        return WidgetPlanner.plan(w, h, rows, scale, fa, ROBOTO);
    }

    @Test
    public void twoByTwoShowsTheThreeDefaultItemsWithStatusLine() throws Exception {
        for (boolean fa : new boolean[]{true, false}) {
            // Typical 2×2 sizes: small phone grid … Pixel grid.
            for (float[] size : new float[][]{{120, 120}, {140, 140}, {160, 170}}) {
                WidgetPlanner.Plan p = plan(size[0], size[1], rows(fa, "usd", "cad", "gold18"), 1f, fa);
                String at = (fa ? "fa " : "en ") + Arrays.toString(size) + " " + p;
                assertEquals(at, 3, p.visible);
                assertEquals(at, 1, p.columns);
                assertFalse(at, p.stacked);
                assertTrue(at, p.footer);
            }
        }
    }

    @Test
    public void oneByOneShowsTheFirstItemOnly() throws Exception {
        WidgetPlanner.Plan p = plan(60, 60, rows(true, "usd", "cad", "gold18"), 1f, true);
        assertEquals(p.toString(), 1, p.visible);
        assertFalse(p.toString(), p.footer);
    }

    @Test
    public void wideWidgetUsesColumnsForTenItems() throws Exception {
        WidgetPlanner.Plan p = plan(300, 150, rows(false, TEN), 1f, false); // 4×2
        assertEquals(p.toString(), 10, p.visible);
        assertTrue(p.toString(), p.columns >= 2);
        assertTrue(p.toString(), p.columns * p.rowsPerColumn >= 10);
    }

    @Test
    public void bigWidgetShowsAllTenWithFullLabels() throws Exception {
        WidgetPlanner.Plan p = plan(330, 420, rows(true, TEN), 1f, true); // 4×4
        assertEquals(p.toString(), 10, p.visible);
        assertEquals(p.toString(), 1, p.columns);
        assertEquals(p.toString(), WidgetPlanner.Label.FLAG_AND_NAME, p.label);
        assertFalse(p.toString(), p.compact);
    }

    @Test
    public void largerTextShowsFewerRows() throws Exception {
        List<WidgetPlanner.Row> ten = rows(false, TEN);
        WidgetPlanner.Plan normal = plan(150, 250, ten, 1f, false);
        WidgetPlanner.Plan huge = plan(150, 250, ten, 1.5f, false);
        assertTrue(normal + " vs " + huge, huge.visible < normal.visible);
        assertTrue(huge.priceSp > normal.priceSp);
        // Text is never shrunk below 85% of the chosen size.
        assertTrue(huge.priceSp >= 0.85f * 1.5f * WidgetPlanner.PRICE_SP - 1e-4);
    }

    @Test
    public void growingNeverShowsFewerItems() throws Exception {
        List<WidgetPlanner.Row> ten = rows(true, TEN);
        int last = 0;
        for (float s = 40; s <= 500; s += 10) {
            WidgetPlanner.Plan p = plan(s, s, ten, 1f, true);
            assertTrue("at " + s + ": " + p, p.visible >= last);
            assertTrue("at " + s + ": " + p, p.visible >= 1);
            last = p.visible;
        }
        assertEquals(10, last);
    }

    @Test
    public void onlyRowsThatNeedItAreShortened() throws Exception {
        List<WidgetPlanner.Row> rows = rows(false, "usd", "gold18");
        WidgetPlanner.Plan p = plan(110, 110, rows, 1f, false);
        assertTrue(p.toString(), p.compact);
        assertFalse("USD fits in full", WidgetPlanner.compactFor(p, rows.get(0), ROBOTO));
        assertTrue("gold needs the short form", WidgetPlanner.compactFor(p, rows.get(1), ROBOTO));
    }

    @Test
    public void keepsTheChosenTextSizeWhenEverythingFits() throws Exception {
        WidgetPlanner.Plan p = plan(250, 250, rows(false, "usd", "cad", "gold18"), 1.3f, false);
        assertEquals(3, p.visible);
        assertEquals(1.3f * WidgetPlanner.PRICE_SP, p.priceSp, 1e-4);
    }

    @Test
    public void tinyWidgetShrinksThePriceToFit() throws Exception {
        WidgetPlanner.Plan p = plan(50, 50, rows(false, "gold18"), 1f, false);
        assertTrue(p.toString(), p.stacked);
        assertTrue(p.priceSp < WidgetPlanner.PRICE_SP);
        assertTrue(p.priceSp >= WidgetPlanner.MIN_PRICE_SP);
    }

    @Test
    public void noItemsMeansNothingVisible() {
        WidgetPlanner.Plan p = plan(140, 140, Collections.emptyList(), 1f, false);
        assertEquals(0, p.visible);
    }
}
