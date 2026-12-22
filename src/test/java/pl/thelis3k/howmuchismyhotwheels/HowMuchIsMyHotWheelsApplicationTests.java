package pl.thelis3k.howmuchismyhotwheels;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.thelis3k.howmuchismyhotwheels.config.DataSeeder;

/**
 * Needs a running MongoDB, so it only runs with RUN_MONGO_TESTS=true.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_MONGO_TESTS", matches = "true")
class HowMuchIsMyHotWheelsApplicationTests {

    // The real seeder would scrape the whole Fandom Wiki into an empty database.
    @MockitoBean
    private DataSeeder dataSeeder;

    @Test
    void contextLoads() {
    }

}
