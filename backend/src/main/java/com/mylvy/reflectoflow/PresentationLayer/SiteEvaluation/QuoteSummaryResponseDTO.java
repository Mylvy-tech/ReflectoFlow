package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.math.BigDecimal;

public record QuoteSummaryResponseDTO(int quoteId, BigDecimal totalAmount, String status) {
}
