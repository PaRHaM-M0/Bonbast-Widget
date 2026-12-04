package com.parham.bonbastwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class CatalogTest {

    @Test
    public void everyKeyExistsInARealBonbastResponse() throws Exception {
        JSONObject real = new JSONObject(ParsingTest.resource("prices.json"));
        for (Catalog.Item item : Catalog.all()) {
            assertTrue(item.id + " sell key " + item.sellKey, real.has(item.sellKey));
            if (item.buyKey != null) assertTrue(item.id + " buy key " + item.buyKey, real.has(item.buyKey));
        }
    }

    @Test
    public void idsAreUniqueAndTextsComplete() {
        Set<String> ids = new HashSet<>();
        for (Catalog.Item item : Catalog.all()) {
            assertTrue("duplicate " + item.id, ids.add(item.id));
            for (boolean fa : new boolean[]{true, false}) {
                assertFalse(item.id, item.name(fa).isEmpty());
                assertFalse(item.id, item.label(fa).isEmpty());
                assertFalse(item.id, item.shortLabel(fa).isEmpty());
                assertFalse(item.id, item.tag(fa).isEmpty());
            }
        }
        assertEquals(37, Catalog.all().size()); // 28 currencies, 3 gold, 5 coins, bitcoin
    }

    @Test
    public void englishWidgetLabelIsTheCurrencyCode() {
        Catalog.Item usd = Catalog.get("usd");
        assertEquals("USD", usd.label(false));
        assertEquals("دلار آمریکا", usd.label(true));
        assertEquals("US Dollar", usd.name(false));
        assertEquals("🇺🇸", usd.tag(true));
    }

    @Test
    public void namesIncludeTheQuotedQuantity() {
        assertEquals("10 Japanese Yen", Catalog.get("jpy").name(false));
        assertEquals("۱۰۰ دینار عراق", Catalog.get("iqd").name(true));
    }

    @Test
    public void defaultsAreKnownAndUnknownIdsAreNull() {
        for (String id : Catalog.DEFAULT_SELECTION) assertNotNull(id, Catalog.get(id));
        assertNull(Catalog.get("nope"));
    }
}
