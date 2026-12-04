package com.parham.bonbastwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Fixtures are real bonbast.com responses captured by SamadiPour/bonbast (MIT). */
public class ParsingTest {

    static String resource(String name) throws IOException {
        try (InputStream in = ParsingTest.class.getClassLoader().getResourceAsStream(name)) {
            assertNotNull("missing test resource " + name, in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static Prices fixture(long now) throws Exception {
        return Prices.fromBonbast(new JSONObject(resource("prices.json")), now);
    }

    private static Catalog.Item item(String id) {
        Catalog.Item item = Catalog.get(id);
        assertNotNull(id, item);
        return item;
    }

    @Test
    public void extractsTokenFromHomePage() throws IOException {
        assertEquals("fef9596724a94ad83fb75df5ad468b96,NQvYk,2026-10-04-18-15-43",
                BonbastClient.parseToken(resource("home.html")));
    }

    @Test
    public void tokenRegexAcceptsSingleQuotesAndEquals() {
        assertEquals("abc,1,2", BonbastClient.parseToken("var x = {param = 'abc,1,2'}"));
        assertNull(BonbastClient.parseToken("<html>no token</html>"));
    }

    @Test
    public void parsesCurrencies() throws Exception {
        Prices p = fixture(42L);
        assertEquals(269300, p.sell(item("usd")), 0);
        assertEquals(269200, p.buy(item("usd")), 0);
        assertEquals(189000, p.sell(item("cad")), 0);
        assertEquals(188900, p.buy(item("cad")), 0);
        assertEquals(303200, p.sell(item("eur")), 0);
        assertEquals(17050, p.sell(item("jpy")), 0); // per 10 yen
        assertEquals("October 04, 2026 18:15", p.lastModified);
        assertEquals("18:15", p.updateClock());
        assertEquals(42L, p.fetchedAt);
    }

    @Test
    public void parsesGoldCoinsAndDollarQuotes() throws Exception {
        Prices p = fixture(0);
        assertEquals(26402419, p.sell(item("gold18")), 0);
        assertEquals(0, p.buy(item("gold18")), 0); // single price
        assertEquals(114370000, p.sell(item("mithqal")), 0);
        assertEquals(271000000, p.sell(item("emami")), 0);
        assertEquals(267000000, p.buy(item("emami")), 0);
        assertEquals(142000000, p.sell(item("azadi_half")), 0);
        assertEquals(138000000, p.buy(item("azadi_half")), 0);
        assertEquals(77500000, p.sell(item("azadi_quarter")), 0);
        assertEquals(38000000, p.sell(item("gerami")), 0);
        assertEquals(4140.61, p.sell(item("ounce")), 1e-9);   // dollars keep cents
        assertEquals(85301.36, p.sell(item("bitcoin")), 1e-9);
    }

    @Test
    public void toleratesCommasBlanksAndZeros() throws Exception {
        JSONObject o = new JSONObject().put("usd1", "299,500").put("usd2", "").put("cad1", 0)
                .put("gol18", "26236206.4");
        Prices p = Prices.fromBonbast(o, 0);
        assertEquals(299500, p.sell(item("usd")), 0);
        assertEquals(0, p.buy(item("usd")), 0);
        assertFalse(p.has(item("cad")));
        assertEquals(26236206, p.sell(item("gold18")), 0); // Toman is rounded
        assertEquals("", p.updateClock());
    }

    @Test(expected = JSONException.class)
    public void rejectsPayloadWithoutPrices() throws Exception {
        Prices.fromBonbast(new JSONObject().put("reset", 1), 0);
    }

    @Test
    public void roundTripsThroughStorage() throws Exception {
        Prices p = fixture(1234L);
        Prices q = Prices.fromJson(p.toJson());
        assertNotNull(q);
        for (Catalog.Item item : Catalog.all()) {
            assertEquals(item.id, p.sell(item), q.sell(item), 0);
            assertEquals(item.id, p.buy(item), q.buy(item), 0);
        }
        assertEquals(p.lastModified, q.lastModified);
        assertEquals(1234L, q.fetchedAt);
        assertNull(Prices.fromJson("not json"));
        assertNull(Prices.fromJson(null));
    }

    /** What version 1 stored in SharedPreferences must still load after the update. */
    @Test
    public void readsVersion1Storage() {
        String v1 = "{\"usd1\":269300,\"usd2\":269200,\"cad1\":189000,\"cad2\":188900,"
                + "\"gol18\":26402419,\"last_modified\":\"October 04, 2026 18:15\",\"fetched_at\":99}";
        Prices p = Prices.fromJson(v1);
        assertNotNull(p);
        assertEquals(269300, p.sell(item("usd")), 0);
        assertEquals(188900, p.buy(item("cad")), 0);
        assertEquals(26402419, p.sell(item("gold18")), 0);
        assertTrue(p.has(item("usd")));
        assertFalse(p.has(item("eur"))); // not stored by v1 → fetched after choosing it
        assertEquals(99L, p.fetchedAt);
    }
}
