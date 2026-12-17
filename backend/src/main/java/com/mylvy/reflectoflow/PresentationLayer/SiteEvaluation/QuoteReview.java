package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record QuoteReview(QuoteDetailsResponseDTO details, Instant expiresAt, List<Line> lines, boolean alreadySent,
                          boolean emailFailed) {
    public QuoteReview(QuoteDetailsResponseDTO details, Instant expiresAt, List<Line> lines) {
        this(details, expiresAt, lines, false, false);
    }

    public record Line(String filmType, BigDecimal areaSqm, BigDecimal pricePerSqm, BigDecimal lineTotal) {}
}
