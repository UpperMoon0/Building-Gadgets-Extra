package com.nstut.buildinggadgetsextra.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.nstut.buildinggadgetsextra.common.PreviewNumbers.*;

class PreviewNumbersTest {
    @Test void abbreviatesAndCarriesRoundedUnits() {
        assertEquals("999",compact(999));
        assertEquals("1k",compact(1000));
        assertEquals("1.2k",compact(1200));
        assertEquals("1.24k",compact(1235));
        assertEquals("1m",compact(999995));
        assertEquals("2.01m",compact(2010000));
        assertEquals("3b",compact(3000000000L));
        assertEquals("4.56t",compact(4561234567890L));
        assertEquals("9223372.04t",compact(Long.MAX_VALUE));
    }

    @Test void comparesBeforeRoundingAndOnlyPairsWhenShort() {
        assertEquals("0 FE / 1 FE",energy(0,1));
        assertEquals("3k FE / 3.88k FE",energy(3000,3880));
        assertEquals("3.88k FE",energy(3880,3880));
        assertEquals("3.88k FE",energy(5000,3880));
        assertEquals("1k FE / 1k FE",energy(1000,1001));
    }
}
