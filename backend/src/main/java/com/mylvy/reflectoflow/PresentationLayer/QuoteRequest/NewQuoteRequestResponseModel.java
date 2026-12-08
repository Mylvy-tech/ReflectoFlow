package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewQuoteRequestResponseModel {
    private String quoteRequestId;
    private String name;

    private String street;
    private String city;
    private String province;
    private String postalCode;

    private RequestedProjectType projectType;
    private Instant requestedAt;
}
