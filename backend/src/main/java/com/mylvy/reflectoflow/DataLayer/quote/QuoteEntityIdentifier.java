package com.mylvy.reflectoflow.DataLayer.quote;

import lombok.Getter;
import org.springframework.data.relational.core.mapping.Column;

import static java.util.UUID.randomUUID;

@Getter
public class QuoteEntityIdentifier {
    @Column("quote_entity_id")
    private String quoteEntityId;

    public QuoteEntityIdentifier(String quoteEntityId) {
        this.quoteEntityId = quoteEntityId;
    }

    public QuoteEntityIdentifier() {
        this.quoteEntityId = randomUUID().toString();
    }
}
