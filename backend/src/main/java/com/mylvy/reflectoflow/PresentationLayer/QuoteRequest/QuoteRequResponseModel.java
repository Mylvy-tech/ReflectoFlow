package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestObjective;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class QuoteRequResponseModel {
    String quoteRequestId;
    QuoteRequestStatus status;
    Instant requestedAt;

    String name;
    String email;
    String phone;

    String street;
    String city;
    String province;
    String postalCode;

    RequestedProjectType projectType;
    Integer requestedWindowCount;
    QuoteRequestObjective mainObjective;
    String desiredFilm;
    Integer privacyImportance;
    String projectDescription;
}
