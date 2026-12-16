package com.mylvy.reflectoflow.DataLayer.quote;

import lombok.Getter;
import org.springframework.data.relational.core.mapping.Column;

import static java.util.UUID.randomUUID;

@Getter
public class QuoteLineIdentifier {
    @Column("quote_line_id")
    private String quoteLineId;

    public QuoteLineIdentifier(String quoteLineId) {
        this.quoteLineId = quoteLineId;
    }

    public QuoteLineIdentifier() {
        this.quoteLineId = randomUUID().toString();
    }
}
