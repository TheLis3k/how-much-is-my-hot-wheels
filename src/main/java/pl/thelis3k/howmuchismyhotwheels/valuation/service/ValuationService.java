package pl.thelis3k.howmuchismyhotwheels.valuation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import pl.thelis3k.howmuchismyhotwheels.controller.dto.FullCarDetailsResponse;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.model.HotWheelsCar;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.repository.HotWheelsCarRepository;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.EbayScraper;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.OlxScraper;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.VintedScraper;
import pl.thelis3k.howmuchismyhotwheels.valuation.dto.PlatformValuation;
import pl.thelis3k.howmuchismyhotwheels.valuation.dto.ValuationResponse;
import pl.thelis3k.howmuchismyhotwheels.valuation.dto.ValuationStatus;
import pl.thelis3k.howmuchismyhotwheels.valuation.model.CarValuation;
import pl.thelis3k.howmuchismyhotwheels.valuation.model.ValuationSource;
import pl.thelis3k.howmuchismyhotwheels.valuation.repository.CarValuationRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class ValuationService {

    // A source without offers saves nothing, so without this pause every request would scrape again.
    private static final Duration RETRY_COOLDOWN = Duration.ofHours(1);

    private final HotWheelsCarRepository carRepository;
    private final CarValuationRepository valuationRepository;
    private final EbayScraper ebayScraper;
    private final VintedScraper vintedScraper;
    private final OlxScraper olxScraper;

    private final Set<String> processingCars = ConcurrentHashMap.newKeySet();
    private final Map<String, LocalDateTime> lastAttempts = new ConcurrentHashMap<>();

    @Autowired
    @Lazy
    private ValuationService self;

    public List<HotWheelsCar> findCarsByName(String name) {
        return carRepository.findByNameContainingIgnoreCase(name);
    }

    public Optional<FullCarDetailsResponse> getExtremeValuation(String type) {
        Optional<CarValuation> valuationOpt;

        if ("max".equalsIgnoreCase(type)) {
            valuationOpt = valuationRepository.findExtremeAmongLatest(-1);
        } else if ("min".equalsIgnoreCase(type)) {
            valuationOpt = valuationRepository.findExtremeAmongLatest(1);
        } else {
            throw new IllegalArgumentException("Invalid valuation type: " + type);
        }

        return valuationOpt.flatMap(val ->
                carRepository.findById(val.getHotWheelsCarId())
                        .map(car -> FullCarDetailsResponse.builder()
                                .car(car)
                                .valuation(getValuationForCar(car.getId(), false))
                                .build())
        );
    }

    public ValuationResponse getValuationForCar(String carId) {
        return getValuationForCar(carId, true);
    }

    public ValuationResponse getValuationForCar(String carId, boolean triggerUpdate) {
        HotWheelsCar car = carRepository.findById(carId)
                .orElseThrow(() -> new RuntimeException("Car not found: " + carId));

        Optional<CarValuation> ebayVal = valuationRepository.findFirstByHotWheelsCarIdAndSourceOrderByValuationDateDesc(carId, ValuationSource.EBAY);
        Optional<CarValuation> vintedVal = valuationRepository.findFirstByHotWheelsCarIdAndSourceOrderByValuationDateDesc(carId, ValuationSource.VINTED);
        Optional<CarValuation> olxVal = valuationRepository.findFirstByHotWheelsCarIdAndSourceOrderByValuationDateDesc(carId, ValuationSource.OLX);

        boolean ebayFresh = isFresh(ebayVal);
        boolean vintedFresh = isFresh(vintedVal);
        boolean olxFresh = isFresh(olxVal);

        ValuationStatus globalStatus;

        if (ebayFresh && vintedFresh && olxFresh) {
            globalStatus = ValuationStatus.FRESH;
        } else {
            boolean isProcessing = processingCars.contains(carId);
            boolean startUpdate = triggerUpdate && !isProcessing && !wasAttemptedRecently(carId);
            boolean hasData = ebayVal.isPresent() || vintedVal.isPresent() || olxVal.isPresent();

            if (isProcessing || startUpdate) {
                globalStatus = hasData ? ValuationStatus.STALE_UPDATING : ValuationStatus.NOT_FOUND_UPDATING;
            } else if (!hasData) {
                globalStatus = ValuationStatus.NOT_FOUND;
            } else {
                boolean allFoundAreFresh = Stream.of(ebayVal, vintedVal, olxVal).filter(Optional::isPresent).allMatch(this::isFresh);
                globalStatus = allFoundAreFresh ? ValuationStatus.FRESH : ValuationStatus.STALE;
            }

            if (startUpdate) {
                self.triggerBackgroundUpdate(car);
            } else if (isProcessing) {
                log.debug("⏳ Auto {} jest już w trakcie wyceny. Pomijam duplikat zlecenia.", car.getName());
            }
        }

        return ValuationResponse.builder()
                .globalStatus(globalStatus)
                .ebay(ebayVal.map(v -> mapToPlatform(v, ebayFresh)).orElse(null))
                .vinted(vintedVal.map(v -> mapToPlatform(v, vintedFresh)).orElse(null))
                .olx(olxVal.map(v -> mapToPlatform(v, olxFresh)).orElse(null))
                .build();
    }

    private boolean isFresh(Optional<CarValuation> val) {
        return val.isPresent() && val.get().getValuationDate().isAfter(LocalDateTime.now().minusDays(7));
    }

    private boolean wasAttemptedRecently(String carId) {
        LocalDateTime lastAttempt = lastAttempts.get(carId);
        return lastAttempt != null && lastAttempt.isAfter(LocalDateTime.now().minus(RETRY_COOLDOWN));
    }

    @Async
    public void triggerBackgroundUpdate(HotWheelsCar car) {
        String carId = car.getId();
        if (wasAttemptedRecently(carId) || !processingCars.add(carId)) {
            return;
        }

        log.info("🔄 [Async] START scrapowania dla: {}", car.getName());

        try {
            scrapeAndSave(car, "eBay", () -> ebayScraper.valuateCar(car));
            scrapeAndSave(car, "Vinted", () -> vintedScraper.valuateCar(car));
            scrapeAndSave(car, "OLX", () -> olxScraper.valuateCar(car));
        } finally {
            lastAttempts.put(carId, LocalDateTime.now());
            processingCars.remove(carId);
            log.info("✅ [Async] KONIEC scrapowania dla: {}", car.getName());
        }
    }

    private void scrapeAndSave(HotWheelsCar car, String sourceName, Supplier<CarValuation> scraperCall) {
        try {
            CarValuation val = scraperCall.get();
            if (val != null && val.getOffersCount() > 0) {
                valuationRepository.save(val);
            }
        } catch (Exception e) {
            log.error("❌ Błąd scrapowania {}: {}", sourceName, e.getMessage());
        }
    }

    private PlatformValuation mapToPlatform(CarValuation val, boolean isFresh) {
        return PlatformValuation.builder()
                .smartPrice(val.getSmartAveragePrice())
                .minPrice(val.getLowestPrice())
                .maxPrice(val.getHighestPrice())
                .maxPriceLink(val.getHighestPriceLink())
                .offersCount(val.getOffersCount())
                .currency(val.getCurrency())
                .valuationDate(val.getValuationDate())
                .isFresh(isFresh)
                .build();
    }
}