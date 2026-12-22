package pl.thelis3k.howmuchismyhotwheels.valuation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.model.HotWheelsCar;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.repository.HotWheelsCarRepository;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.EbayScraper;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.OlxScraper;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.VintedScraper;
import pl.thelis3k.howmuchismyhotwheels.valuation.dto.ValuationStatus;
import pl.thelis3k.howmuchismyhotwheels.valuation.model.CarValuation;
import pl.thelis3k.howmuchismyhotwheels.valuation.model.ValuationSource;
import pl.thelis3k.howmuchismyhotwheels.valuation.repository.CarValuationRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValuationServiceTest {

    private static final String CAR_ID = "car-1";

    @Mock
    private HotWheelsCarRepository carRepository;
    @Mock
    private CarValuationRepository valuationRepository;
    @Mock
    private EbayScraper ebayScraper;
    @Mock
    private VintedScraper vintedScraper;
    @Mock
    private OlxScraper olxScraper;

    @InjectMocks
    private ValuationService service;

    @BeforeEach
    void setUp() {
        // Without the Spring proxy the "background" update runs synchronously.
        ReflectionTestUtils.setField(service, "self", service);
        when(carRepository.findById(CAR_ID))
                .thenReturn(Optional.of(HotWheelsCar.builder().id(CAR_ID).name("Twin Mill").build()));
        lenient().when(valuationRepository.findFirstByHotWheelsCarIdAndSourceOrderByValuationDateDesc(eq(CAR_ID), any()))
                .thenReturn(Optional.empty());
    }

    @Test
    void doesNotScrapeAgainRightAfterAnAttemptWithoutOffers() {
        assertEquals(ValuationStatus.NOT_FOUND_UPDATING, service.getValuationForCar(CAR_ID).getGlobalStatus());
        assertEquals(ValuationStatus.NOT_FOUND, service.getValuationForCar(CAR_ID).getGlobalStatus());

        verify(ebayScraper, times(1)).valuateCar(any());
        verify(vintedScraper, times(1)).valuateCar(any());
        verify(olxScraper, times(1)).valuateCar(any());
    }

    @Test
    void isFreshWhenOneSourceHasNoOffersAfterAnAttempt() {
        stored(ValuationSource.EBAY, LocalDateTime.now());

        assertEquals(ValuationStatus.STALE_UPDATING, service.getValuationForCar(CAR_ID).getGlobalStatus());
        assertEquals(ValuationStatus.FRESH, service.getValuationForCar(CAR_ID).getGlobalStatus());

        verify(ebayScraper, times(1)).valuateCar(any());
    }

    @Test
    void reportsStaleDataWithoutUpdateWhenUpdatesAreNotTriggered() {
        stored(ValuationSource.EBAY, LocalDateTime.now().minusDays(8));

        assertEquals(ValuationStatus.STALE, service.getValuationForCar(CAR_ID, false).getGlobalStatus());

        verifyNoInteractions(ebayScraper, vintedScraper, olxScraper);
    }

    private void stored(ValuationSource source, LocalDateTime date) {
        when(valuationRepository.findFirstByHotWheelsCarIdAndSourceOrderByValuationDateDesc(CAR_ID, source))
                .thenReturn(Optional.of(CarValuation.builder()
                        .hotWheelsCarId(CAR_ID).source(source).offersCount(1).valuationDate(date).build()));
    }
}
