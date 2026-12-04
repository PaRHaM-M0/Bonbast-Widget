package com.parham.bonbastwidget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class SettingsTest {

    @Test
    public void offersTheRequestedIntervals() {
        assertEquals("[15, 30, 60, 120, 240, 720, 1440]", Arrays.toString(Settings.INTERVALS));
    }

    @Test
    public void migratesVersion1Intervals() {
        assertEquals(15, Settings.normalizeInterval(1));
        assertEquals(15, Settings.normalizeInterval(5));
        assertEquals(15, Settings.normalizeInterval(15));
        assertEquals(30, Settings.normalizeInterval(30));
        assertEquals(60, Settings.normalizeInterval(45));
        assertEquals(1440, Settings.normalizeInterval(1440));
        assertEquals(1440, Settings.normalizeInterval(100_000));
    }

    @Test
    public void parsesItemSelection() {
        assertEquals(Catalog.DEFAULT_SELECTION, Settings.parseItems(null));
        assertEquals(Catalog.DEFAULT_SELECTION, Settings.parseItems(""));
        assertEquals(Catalog.DEFAULT_SELECTION, Settings.parseItems("unknown"));
        assertEquals(Arrays.asList("eur", "usd"), Settings.parseItems("eur, usd,removed_id,eur"));
    }

    @Test
    public void capsSelectionAtTen() {
        String twelve = "usd,eur,gbp,chf,cad,aud,sek,nok,rub,thb,sgd,hkd";
        List<String> ids = Settings.parseItems(twelve);
        assertEquals(Settings.MAX_ITEMS, ids.size());
        assertEquals("usd", ids.get(0));
        assertEquals("rub,thb", String.join(",", ids.subList(8, 10)));
        assertEquals("usd,eur,gbp,chf,cad,aud,sek,nok,rub,thb", Settings.joinItems(Arrays.asList(twelve.split(","))));
    }

    @Test
    public void normalizesLanguageAndTextSize() {
        assertEquals("fa", Settings.normalizeLanguage(null));
        assertEquals("en", Settings.normalizeLanguage("en"));
        assertEquals("system", Settings.normalizeLanguage("system"));
        assertEquals("fa", Settings.normalizeLanguage("de"));
        assertEquals(Settings.DEFAULT_TEXT_SCALE, Settings.normalizeTextScale(-1));
        assertEquals(Settings.DEFAULT_TEXT_SCALE, Settings.normalizeTextScale(99));
        assertEquals(4, Settings.normalizeTextScale(4));
        assertEquals(1f, Settings.TEXT_SCALES[Settings.DEFAULT_TEXT_SCALE], 0f);
    }
}
