package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.util.List;

public record QuoteBreakdownResponseDTO(QuoteDetailsResponseDTO details, List<QuoteReview.Line> lines) {
}
