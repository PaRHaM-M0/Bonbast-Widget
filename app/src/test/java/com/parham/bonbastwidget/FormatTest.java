package com.parham.bonbastwidget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FormatTest {

    private static final Catalog.Unit T = Catalog.Unit.TOMAN, D = Catalog.Unit.USD;

    @Test
    public void groupsNumbers() {
        assertEquals("299,500", Format.price(299500, false));
        assertEquals("۲۹۹٬۵۰۰", Format.price(299500, true));
        assertEquals("26,236,206", Format.price(26236206, false));
        assertEquals("950", Format.price(950, false));
        assertEquals("1,000", Format.price(1000, false));
        assertEquals("—", Format.price(0, true));
        assertEquals("۱۸:۲۸", Format.digits("18:28"));
    }

    @Test
    public void formatsMoneyInItsUnit() {
        assertEquals("269,300", Format.money(269300, T, false));
        assertEquals("$4,140.61", Format.money(4140.61, D, false));
        assertEquals("$4,140.60", Format.money(4140.6, D, false));
        assertEquals("$85,301", Format.money(85301.36, D, false));
        assertEquals("$۴٬۱۴۰٫۶۱", Format.money(4140.61, D, true));
        assertEquals("—", Format.money(0, D, false));
        assertEquals("—", Format.money(Double.NaN, T, false));
    }

    @Test
    public void compactsOnlyLargeValues() {
        assertEquals("269,300", Format.compact(269300, T, false, false));
        assertEquals("1.25M", Format.compact(1_250_000, T, false, false));
        assertEquals("26.4M", Format.compact(26_402_419, T, false, false));
        assertEquals("271M", Format.compact(271_000_000, T, false, false));
        assertEquals("1,250M", Format.compact(1_250_000_000d, T, false, false));
        assertEquals("2M", Format.compact(2_000_000, T, false, false));
        assertEquals("۲۶٫۴م", Format.compact(26_402_419, T, true, true));
        assertEquals("26.4م", Format.compact(26_402_419, T, false, true));
        assertEquals("$85.3K", Format.compact(85301.36, D, false, false));
        assertEquals("$4,140.61", Format.compact(4140.61, D, false, false));
        assertEquals("10M", Format.compact(9_999_999, T, false, false)); // rounding carries
    }

    @Test
    public void formatsChanges() {
        assertEquals("+200", Format.delta(200, false));
        assertEquals("−1,500", Format.delta(-1500, false));
        assertEquals("+200", Format.delta(200.0, T, false));
        assertEquals("−$12.50", Format.delta(-12.5, D, false));
        assertEquals("", Format.delta(0.0, T, false));
    }
}
