package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import java.util.UUID;
import lombok.Getter;
import org.springframework.data.relational.core.mapping.Column;
import lombok.Getter;

import java.util.UUID;

@Getter
public class QuoteRequestIdentifier {
    @Column("quote_request_id")
    private String quoteRequestId;

    public QuoteRequestIdentifier(String quoteRequestId){
        this.quoteRequestId = quoteRequestId;
    }

    public QuoteRequestIdentifier(){
        this.quoteRequestId = UUID.randomUUID().toString();
    }
}
