
package com.mylvy.reflectoflow.BusinessLayer.quotePricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.mylvy.reflectoflow.DataLayer.quotePricing.FilmPrice;
import com.mylvy.reflectoflow.DataLayer.quotePricing.FilmPriceIdentifier;
import com.mylvy.reflectoflow.DataLayer.quotePricing.FilmPriceRepository;
import com.mylvy.reflectoflow.DataLayer.quotePricing.LabourRate;
import com.mylvy.reflectoflow.DataLayer.quotePricing.LabourRateIdentifier;
import com.mylvy.reflectoflow.DataLayer.quotePricing.LabourRateRepository;
import com.mylvy.reflectoflow.MappingLayer.quotePricing.FilmPriceResponseMapper;
import com.mylvy.reflectoflow.MappingLayer.quotePricing.LabourRateResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.FilmPriceResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.LabourRateResponseDTO;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class QuotePricingServiceImplTest {

    @Mock
    private FilmPriceRepository filmPriceRepository;

    @Mock
    private LabourRateRepository labourRateRepository;

    @Mock
    private FilmPriceResponseMapper filmPriceResponseMapper;

    @Mock
    private LabourRateResponseMapper labourRateResponseMapper;

    private QuotePricingServiceImpl service;

    private FilmPrice privacyPrice;
    private FilmPrice heatPrice;
    private LabourRate labourRate;

    private FilmPriceResponseDTO privacyResponse;
    private FilmPriceResponseDTO heatResponse;
    private LabourRateResponseDTO labourResponse;

    @BeforeEach
    void setUp() {
        service = new QuotePricingServiceImpl(
                filmPriceRepository,
                filmPriceResponseMapper,
                labourRateResponseMapper,
                labourRateRepository
        );

        privacyPrice = new FilmPrice(
                1,
                new FilmPriceIdentifier("film-privacy"),
                "PRIVACY",
                new BigDecimal("45.00"),
                Instant.parse("2026-12-11T10:00:00Z")
        );

        heatPrice = new FilmPrice(
                2,
                new FilmPriceIdentifier("film-heat"),
                "HEAT",
                new BigDecimal("65.00"),
                Instant.parse("2026-12-11T10:00:00Z")
        );

        labourRate = new LabourRate(
                1,
                new LabourRateIdentifier("labour-rate-1"),
                new BigDecimal("55.00"),
                Instant.parse("2026-12-11T10:00:00Z")
        );

        privacyResponse = new FilmPriceResponseDTO(
                "film-privacy", "PRIVACY", new BigDecimal("45.00")
        );

        heatResponse = new FilmPriceResponseDTO(
                "film-heat", "HEAT", new BigDecimal("65.00")
        );

        labourResponse = new LabourRateResponseDTO(
                "labour-rate-1", new BigDecimal("55.00")
        );
    }

    @Test
    void getAllFilmPrices_returnsAllMappedPricesInRepositoryOrder() {
        when(filmPriceRepository.findAllByOrderByFilmTypeAsc())
                .thenReturn(Flux.just(privacyPrice, heatPrice));

        when(filmPriceResponseMapper.toResponseDTO(privacyPrice))
                .thenReturn(privacyResponse);
        when(filmPriceResponseMapper.toResponseDTO(heatPrice))
                .thenReturn(heatResponse);

        StepVerifier.create(service.getAllFilmPrices())
                .expectNext(privacyResponse)
                .expectNext(heatResponse)
                .verifyComplete();

        verify(filmPriceRepository).findAllByOrderByFilmTypeAsc();
        verify(filmPriceResponseMapper).toResponseDTO(privacyPrice);
        verify(filmPriceResponseMapper).toResponseDTO(heatPrice);
    }

    @Test
    void getAllFilmPrices_returnsEmptyFluxWhenNoPricesExist() {
        when(filmPriceRepository.findAllByOrderByFilmTypeAsc())
                .thenReturn(Flux.empty());

        StepVerifier.create(service.getAllFilmPrices())
                .verifyComplete();

        verify(filmPriceRepository).findAllByOrderByFilmTypeAsc();
        verifyNoInteractions(filmPriceResponseMapper);
    }

    @Test
    void getFilmPrice_returnsMappedPriceForRequestedFilmType() {
        when(filmPriceRepository.findByFilmType("PRIVACY"))
                .thenReturn(Mono.just(privacyPrice));

        when(filmPriceResponseMapper.toResponseDTO(privacyPrice))
                .thenReturn(privacyResponse);

        StepVerifier.create(service.getFilmPrice("PRIVACY"))
                .assertNext(response -> {
                    assertThat(response.getFilmType()).isEqualTo("PRIVACY");
                    assertThat(response.getPricePerSqm())
                            .isEqualByComparingTo("45.00");
                    assertThat(response.getFilmPriceIdentifier())
                            .isEqualTo("film-privacy");
                })
                .verifyComplete();

        verify(filmPriceRepository).findByFilmType("PRIVACY");
        verify(filmPriceResponseMapper).toResponseDTO(privacyPrice);
    }

    @Test
    void getFilmPrice_returnsEmptyWhenFilmTypeDoesNotExist() {
        when(filmPriceRepository.findByFilmType("UNKNOWN"))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.getFilmPrice("UNKNOWN"))
                .verifyComplete();

        verify(filmPriceRepository).findByFilmType("UNKNOWN");
        verifyNoInteractions(filmPriceResponseMapper);
    }

    @Test
    void getLabourRate_returnsMappedHourlyRate() {
        when(labourRateRepository.findFirstBy())
                .thenReturn(Mono.just(labourRate));

        when(labourRateResponseMapper.toResponseDTO(labourRate))
                .thenReturn(labourResponse);

        StepVerifier.create(service.getLabourRate())
                .assertNext(response -> {
                    assertThat(response.getLabourRateId())
                            .isEqualTo("labour-rate-1");
                    assertThat(response.getHourlyRate())
                            .isEqualByComparingTo("55.00");
                })
                .verifyComplete();

        verify(labourRateRepository).findFirstBy();
        verify(labourRateResponseMapper).toResponseDTO(labourRate);
    }

    @Test
    void getLabourRate_returnsEmptyWhenConfigurationDoesNotExist() {
        when(labourRateRepository.findFirstBy())
                .thenReturn(Mono.empty());

        StepVerifier.create(service.getLabourRate())
                .verifyComplete();

        verify(labourRateRepository).findFirstBy();
        verifyNoInteractions(labourRateResponseMapper);
    }
}
