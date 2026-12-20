package com.nstut.buildinggadgetsextra.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Display only. Always compare the original amounts before rounding. */
public final class PreviewNumbers {
    private static final String[] UNITS={"","k","m","b","t"};

    private PreviewNumbers() {}

    public static String compact(long value) {
        if (value<1000) return Long.toString(value);
        for (int i=1; ; i++) {
            BigDecimal scaled=BigDecimal.valueOf(value,3*i).setScale(2,RoundingMode.HALF_UP);
            if (i==UNITS.length-1 || scaled.compareTo(BigDecimal.valueOf(1000))<0)
                return scaled.stripTrailingZeros().toPlainString()+UNITS[i];
        }
    }

    public static String energy(long available,long cost) {
        return (available<cost?compact(available)+" FE / ":"")+compact(cost)+" FE";
    }
}
