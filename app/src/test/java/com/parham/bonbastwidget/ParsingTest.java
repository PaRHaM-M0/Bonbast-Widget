package com.parham.bonbastwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Fixtures are real bonbast.com responses captured by SamadiPour/bonbast (MIT). */
public class ParsingTest {

    private static String resource(String name) throws IOException {
        try (InputStream in = ParsingTest.class.getClassLoader().getResourceAsStream(name)) {
            assertNotNull("missing test resource " + name, in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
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
    public void parsesJsonEndpoint() throws Exception {
        Prices p = Prices.fromBonbast(new JSONObject(resource("prices.json")), 42L);
        assertEquals(269300, p.usdSell);
        assertEquals(269200, p.usdBuy);
        assertEquals(189000, p.cadSell);
        assertEquals(188900, p.cadBuy);
        assertEquals(26402419, p.goldGram);
        assertEquals("October 04, 2026 18:15", p.lastModified);
        assertEquals("18:15", p.updateClock());
        assertEquals(42L, p.fetchedAt);
    }

    @Test
    public void toleratesCommasBlanksAndZeros() throws Exception {
        JSONObject o = new JSONObject().put("usd1", "299,500").put("usd2", "").put("cad1", 0).put("gol18", "26236206.4");
        Prices p = Prices.fromBonbast(o, 0);
        assertEquals(299500, p.usdSell);
        assertEquals(0, p.usdBuy);
        assertEquals(0, p.cadSell);
        assertEquals(26236206, p.goldGram);
        assertEquals("", p.updateClock());
    }

    @Test(expected = JSONException.class)
    public void rejectsPayloadWithoutPrices() throws Exception {
        Prices.fromBonbast(new JSONObject().put("reset", 1), 0);
    }

    @Test
    public void roundTripsThroughStorage() throws Exception {
        Prices p = Prices.fromBonbast(new JSONObject(resource("prices.json")), 1234L);
        Prices q = Prices.fromJson(p.toJson());
        assertNotNull(q);
        assertEquals(p.usdSell, q.usdSell);
        assertEquals(p.cadBuy, q.cadBuy);
        assertEquals(p.goldGram, q.goldGram);
        assertEquals(p.lastModified, q.lastModified);
        assertEquals(1234L, q.fetchedAt);
        assertNull(Prices.fromJson("not json"));
    }

    @Test
    public void formatsNumbers() {
        assertEquals("299,500", Format.price(299500, false));
        assertEquals("۲۹۹٬۵۰۰", Format.price(299500, true));
        assertEquals("26,236,206", Format.price(26236206, false));
        assertEquals("950", Format.price(950, false));
        assertEquals("1,000", Format.price(1000, false));
        assertEquals("—", Format.price(0, true));
        assertEquals("+200", Format.delta(200, false));
        assertEquals("−1,500", Format.delta(-1500, false));
        assertEquals("۱۸:۲۸", Format.digits("18:28"));
    }
}
