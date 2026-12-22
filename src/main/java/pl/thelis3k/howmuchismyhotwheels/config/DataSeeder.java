package pl.thelis3k.howmuchismyhotwheels.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.repository.HotWheelsCarRepository;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.FandomScraper;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final HotWheelsCarRepository carRepository;
    private final FandomScraper fandomScraper;

    @Override
    public void run(String... args) {
        long existingCars = carRepository.count();
        if (existingCars > 0) {
            log.info("Katalog zawiera już {} aut, pomijam pobieranie.", existingCars);
            return;
        }

        log.info("Katalog jest pusty, pobieram wszystkie lata z Fandom Wiki...");
        fandomScraper.scrapeAllYears();
    }
}
