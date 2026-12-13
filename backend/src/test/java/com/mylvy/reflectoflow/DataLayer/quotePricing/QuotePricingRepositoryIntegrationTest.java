package com.mylvy.reflectoflow.DataLayer.quotePricing;


import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import reactor.test.StepVerifier;

@SpringBootTest
@ActiveProfiles("test")
class QuotePricingRepositoryIntegrationTest {

    @Autowired
    private FilmPriceRepository filmPriceRepository;

    @Autowired
    private LabourRateRepository labourRateRepository;

    @Test
    void seededFilmPrices_canBeReadFromDatabase() {
        StepVerifier.create(
                        filmPriceRepository.findAllByOrderByFilmTypeAsc().collectList()
                )
                .assertNext(prices -> {
                    assertThat(prices)
                            .extracting(FilmPrice::getFilmType)
                            .containsExactly(
                                    "APPEARANCE",
                                    "DECORATIVE",
                                    "GLARE",
                                    "HEAT",
                                    "PRIVACY",
                                    "SECURITY",
                                    "SOLAR",
                                    "UV"
                            );
                    assertThat(prices)
                            .extracting(FilmPrice::getPricePerSqm)
                            .containsExactly(
                                    new BigDecimal("95.00"),
                                    new BigDecimal("95.00"),
                                    new BigDecimal("85.00"),
                                    new BigDecimal("65.00"),
                                    new BigDecimal("45.00"),
                                    new BigDecimal("85.00"),
                                    new BigDecimal("65.00"),
                                    new BigDecimal("85.00")
                            );                })
                .verifyComplete();
    }

    @Test
    void seededLabourRate_canBeReadFromDatabase() {
        StepVerifier.create(labourRateRepository.findFirstBy())
                .assertNext(rate ->
                        assertThat(rate.getHourlyRate())
                                .isEqualByComparingTo("55.00")
                )
                .verifyComplete();
    }
}