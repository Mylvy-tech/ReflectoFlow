package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestObjective;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteRequRequestModel {

    // Contact details (required)
    private String name;
    private String email;
    private String phone;

    // Site address (required)
    private String street;
    private String city;
    private String province;
    private String postalCode;

    // The project (required)
    private RequestedProjectType projectType;
    private Integer requestedWindowCount;

    // Optional
    private QuoteRequestObjective mainObjective;
    private String desiredFilm;            // empty means the Visitor wants advice on which film to choose
    private Integer privacyImportance;     // 1 to 5, when supplied
    private String projectDescription;
}

