package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO.Status;
import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class QuoteOutcomeResponseDTOTest {
    private static final QuoteSummaryResponseDTO DRAFT = new QuoteSummaryResponseDTO(7, new BigDecimal("120.00"), "DRAFT");

    @Test
    void keepsTheDraftOrConfirmedCalculationFailure() {
        assertThat(new QuoteOutcomeResponseDTO(Status.DRAFT_READY, DRAFT).draftQuote()).isEqualTo(DRAFT);
        assertThat(new QuoteOutcomeResponseDTO(Status.CALCULATION_FAILED, null).status())
                .isEqualTo(Status.CALCULATION_FAILED);
    }

    @ParameterizedTest
    @MethodSource("inconsistentOutcomes")
    void treatsAnInconsistentOutcomeAsUnknown(Status status, QuoteSummaryResponseDTO quote) {
        QuoteOutcomeResponseDTO outcome = new QuoteOutcomeResponseDTO(status, quote);

        assertThat(outcome.status()).isEqualTo(Status.UNKNOWN);
        assertThat(outcome.draftQuote()).isNull();
    }

    private static Stream<Arguments> inconsistentOutcomes() {
        return Stream.of(
                Arguments.of(Status.DRAFT_READY, null),
                Arguments.of(Status.DRAFT_READY, new QuoteSummaryResponseDTO(7, new BigDecimal("120.00"), "SENT")),
                Arguments.of(Status.CALCULATION_FAILED, DRAFT),
                Arguments.of(Status.UNKNOWN, DRAFT),
                Arguments.of(null, null));
    }
}
