package pl.thelis3k.howmuchismyhotwheels.scrapper.engine;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.model.HotWheelsCar;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.repository.HotWheelsCarRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FandomScraperTest {

    private static final Document PAGE = Jsoup.parse("""
            <table class="wikitable">
              <tr><th>Toy #</th><th>Model Name</th></tr>
              <tr><td>AAA11</td><td>Twin Mill</td></tr>
              <tr><td>AAA11</td><td>Twin Mill</td></tr>
              <tr><td>BBB22</td><td>Bone Shaker</td></tr>
            </table>
            """);

    private final Map<String, HotWheelsCar> carsByToyId = new HashMap<>();

    @Mock
    private HotWheelsCarRepository repository;

    private FandomScraper scraper;

    @BeforeEach
    void setUp() {
        when(repository.findByToyId(anyString()))
                .thenAnswer(call -> Optional.ofNullable(carsByToyId.get(call.<String>getArgument(0))));
        when(repository.save(any())).thenAnswer(call -> {
            HotWheelsCar car = call.getArgument(0);
            car.setId(car.getToyId());
            carsByToyId.put(car.getToyId(), car);
            return car;
        });
        scraper = new FandomScraper(repository);
    }

    @Test
    void countsVersionsWithinOneRun() {
        scraper.parseAndSave(PAGE, 2020, new HashMap<>());

        assertEquals(2, carsByToyId.get("AAA11").getVersions());
        assertEquals(1, carsByToyId.get("BBB22").getVersions());
    }

    @Test
    void repeatedRunsDoNotInflateVersions() {
        for (int run = 0; run < 3; run++) {
            scraper.parseAndSave(PAGE, 2020, new HashMap<>());
        }

        assertEquals(2, carsByToyId.get("AAA11").getVersions());
        assertEquals(1, carsByToyId.get("BBB22").getVersions());
    }
}
