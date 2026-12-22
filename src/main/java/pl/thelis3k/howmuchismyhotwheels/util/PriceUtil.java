package pl.thelis3k.howmuchismyhotwheels.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PriceUtil {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public static int toCents(String rawPrice) {
        if (rawPrice == null || rawPrice.isBlank()) return 0;

        String clean = normalizeSeparators(rawPrice.replaceAll("[^0-9,.]", ""));

        try {
            return new BigDecimal(clean).multiply(HUNDRED).intValue();
        } catch (Exception e) {
            return 0;
        }
    }

    // The last separator is a decimal point only when 1-2 digits follow it: "1.234,50", "1,234.50", "12,5".
    // Every other separator groups thousands: "1.234", "1.234.567".
    private static String normalizeSeparators(String price) {
        String clean = price.replaceAll("[,.]+$", "");
        int last = Math.max(clean.lastIndexOf(','), clean.lastIndexOf('.'));
        if (last < 0 || clean.length() - last - 1 > 2) {
            return clean.replaceAll("[,.]", "");
        }
        return clean.substring(0, last).replaceAll("[,.]", "") + "." + clean.substring(last + 1);
    }

    public static BigDecimal toMajor(int cents) {
        return BigDecimal.valueOf(cents).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}