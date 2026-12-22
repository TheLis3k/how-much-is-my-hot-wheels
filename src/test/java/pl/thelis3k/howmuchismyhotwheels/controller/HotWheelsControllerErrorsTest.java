package pl.thelis3k.howmuchismyhotwheels.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.thelis3k.howmuchismyhotwheels.exception.GlobalExceptionHandler;
import pl.thelis3k.howmuchismyhotwheels.hotwheels.repository.HotWheelsCarRepository;
import pl.thelis3k.howmuchismyhotwheels.valuation.repository.CarValuationRepository;
import pl.thelis3k.howmuchismyhotwheels.valuation.service.ValuationService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class HotWheelsControllerErrorsTest {

    @Mock
    private HotWheelsCarRepository carRepository;
    @Mock
    private ValuationService valuationService;
    @Mock
    private CarValuationRepository carValuationRepository;

    @InjectMocks
    private HotWheelsController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsBadRequestForNonNumericYear() throws Exception {
        mockMvc.perform(get("/api/cars/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void doesNotExposeInternalErrorDetails() throws Exception {
        when(carRepository.findDistinctReleaseYears()).thenThrow(new IllegalStateException("secret-host:27017"));

        mockMvc.perform(get("/api/years"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secret-host"))));
    }
}
