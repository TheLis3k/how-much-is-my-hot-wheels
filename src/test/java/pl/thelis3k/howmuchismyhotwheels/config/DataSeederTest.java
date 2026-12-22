package pl.thelis3k.howmuchismyhotwheels.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.repository.HotWheelsCarRepository;
import pl.thelis3k.howmuchismyhotwheels.scrapper.engine.FandomScraper;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataSeederTest {

    @Mock
    private HotWheelsCarRepository carRepository;

    @Mock
    private FandomScraper fandomScraper;

    @InjectMocks
    private DataSeeder dataSeeder;

    @Test
    void scrapesWholeCatalogueWhenDatabaseIsEmpty() {
        when(carRepository.count()).thenReturn(0L);

        dataSeeder.run();

        verify(fandomScraper).scrapeAllYears();
        verifyNoMoreInteractions(fandomScraper);
    }

    @Test
    void doesNotScrapeWhenCatalogueAlreadyExists() {
        when(carRepository.count()).thenReturn(1L);

        dataSeeder.run();

        verifyNoInteractions(fandomScraper);
    }
}
