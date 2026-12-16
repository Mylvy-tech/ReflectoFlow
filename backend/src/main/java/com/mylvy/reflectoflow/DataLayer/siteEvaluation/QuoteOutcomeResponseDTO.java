package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteOutcomeStatus;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteOutcomeResponseDTO {

    private QuoteOutcomeStatus status;
    private QuoteDetailsResponseDTO draftQuote;
}