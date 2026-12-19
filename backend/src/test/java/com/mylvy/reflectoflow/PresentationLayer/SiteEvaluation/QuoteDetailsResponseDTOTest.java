package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class QuoteDetailsResponseDTOTest {

    @Test
    void legacyConstructorShouldInitializeFieldsAndDefaultLineItemsToEmptyList() {
        QuoteDetailsResponseDTO dto = new QuoteDetailsResponseDTO(
                1,
                new BigDecimal("100.00"),
                new BigDecimal("50.00"),
                new BigDecimal("150.00"),
                new BigDecimal("7.50"),
                new BigDecimal("14.96"),
                new BigDecimal("172.46"),
                "DRAFT",
                new BigDecimal("0.05"),
                new BigDecimal("0.09975"),
                new BigDecimal("1.00"),
                new BigDecimal("50.00")
        );

        assertThat(dto.getQuoteId()).isEqualTo(1);
        assertThat(dto.getMaterialAmount()).isEqualByComparingTo("100.00");
        assertThat(dto.getLabourAmount()).isEqualByComparingTo("50.00");
        assertThat(dto.getSubtotal()).isEqualByComparingTo("150.00");
        assertThat(dto.getGstAmount()).isEqualByComparingTo("7.50");
        assertThat(dto.getQstAmount()).isEqualByComparingTo("14.96");
        assertThat(dto.getTotalAmount()).isEqualByComparingTo("172.46");
        assertThat(dto.getStatus()).isEqualTo("DRAFT");
        assertThat(dto.getGstRate()).isEqualByComparingTo("0.05");
        assertThat(dto.getQstRate()).isEqualByComparingTo("0.09975");
        assertThat(dto.getLabourHours()).isEqualByComparingTo("1.00");
        assertThat(dto.getHourlyRate()).isEqualByComparingTo("50.00");
        assertThat(dto.getLineItems()).isEmpty();
    }
}