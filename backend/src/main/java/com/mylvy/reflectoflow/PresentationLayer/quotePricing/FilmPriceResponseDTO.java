package com.mylvy.reflectoflow.PresentationLayer.quotePricing;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestObjective;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FilmPriceResponseDTO {
    private  String filmPriceIdentifier;
    private String filmType;
    private BigDecimal pricePerSqm;
}
