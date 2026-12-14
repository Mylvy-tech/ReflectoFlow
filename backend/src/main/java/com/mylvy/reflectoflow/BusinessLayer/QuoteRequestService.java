package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.NewQuoteRequestResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;

import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface QuoteRequestService {



    // language: "fr" or "en" (see SupportedLanguage). Saved with the request; the emails use it.
    Mono<QuoteRequResponseModel> createQuoteRequest(Mono<QuoteRequRequestModel> requestModel, String language);

    Flux<NewQuoteRequestResponseModel> getNewQuoteRequests();

    Mono<NewQuoteRequestResponseModel> getNewQuoteRequest(String quoteRequestId);

    Mono<QuoteRequest> findQuoteRequest(int id);

    Flux<QuoteRequest> findQuoteRequests(List<Integer> ids);

}
