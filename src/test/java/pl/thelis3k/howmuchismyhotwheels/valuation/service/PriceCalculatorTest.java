package pl.thelis3k.howmuchismyhotwheels.valuation.service;

import org.junit.jupiter.api.Test;
import pl.thelis3k.howmuchismyhotwheels.valuation.service.ValuationMetrics.Offer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceCalculatorTest {

    private final PriceCalculator calculator = new PriceCalculator();

    @Test
    void returnsZerosForEmptyList() {
        ValuationMetrics metrics = calculator.calculate(new ArrayList<>());

        assertEquals(0, metrics.getCount());
        assertEquals(0.0, metrics.getMin());
        assertEquals(0.0, metrics.getMax());
        assertEquals(0.0, metrics.getAverage());
        assertEquals(0.0, metrics.getSmartAverage());
        assertEquals("", metrics.getMaxLink());
    }

    @Test
    void usesPlainAverageBelowFiveOffers() {
        ValuationMetrics metrics = calculator.calculate(offers(10_000, 1_000, 3_000, 2_000));

        assertEquals(4, metrics.getCount());
        assertEquals(10.0, metrics.getMin());
        assertEquals(100.0, metrics.getMax());
        assertEquals("link-10000", metrics.getMaxLink());
        assertEquals(40.0, metrics.getAverage());
        assertEquals(40.0, metrics.getSmartAverage());
    }

    @Test
    void dropsCheapestAndMostExpensiveOfferFromFiveOffers() {
        ValuationMetrics metrics = calculator.calculate(offers(50_000, 2_000, 100, 4_000, 3_000));

        assertEquals(5, metrics.getCount());
        assertEquals(1.0, metrics.getMin());
        assertEquals(500.0, metrics.getMax());
        assertEquals("link-50000", metrics.getMaxLink());
        assertEquals(118.2, metrics.getAverage());
        assertEquals(30.0, metrics.getSmartAverage());
    }

    @Test
    void dropsTenPercentFromEachEndOfLargerLists() {
        int[] prices = new int[20];
        Arrays.fill(prices, 2_000);
        prices[0] = 100;
        prices[1] = 200;
        prices[18] = 90_000;
        prices[19] = 100_000;

        ValuationMetrics metrics = calculator.calculate(offers(prices));

        assertEquals(20, metrics.getCount());
        assertEquals(20.0, metrics.getSmartAverage());
    }

    // calculate() sorts the list in place, so it has to be mutable.
    private static List<Offer> offers(int... pricesInCents) {
        return Arrays.stream(pricesInCents)
                .mapToObj(cents -> new Offer(cents, "link-" + cents))
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
