package pl.thelis3k.howmuchismyhotwheels.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceUtilTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "12,50 zł       | 1250",
            "12.50          | 1250",
            "PLN 7,99       | 799",
            "15 zł          | 1500",
            "1 234,50 zł    | 123450",
            "1.234,50 zł    | 123450",
            "1,234.50       | 123450",
            "1.234.567,89   | 123456789",
            "1.234 zł       | 123400",
            "12,5 zł        | 1250",
            "12,50 zł.      | 1250",
            "0,01 zł        | 1"
    })
    void parsesPriceToCents(String rawPrice, int expectedCents) {
        assertEquals(expectedCents, PriceUtil.toCents(rawPrice));
    }

    @Test
    void ignoresNonBreakingSpaces() {
        assertEquals(123450, PriceUtil.toCents("1\u00A0234,50\u00A0zł"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "Za darmo"})
    void returnsZeroWhenThereIsNoPrice(String rawPrice) {
        assertEquals(0, PriceUtil.toCents(rawPrice));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0.00",
            "5, 0.05",
            "1250, 12.50",
            "123450, 1234.50"
    })
    void convertsCentsToMajorUnits(int cents, BigDecimal expected) {
        assertEquals(expected, PriceUtil.toMajor(cents));
    }
}
