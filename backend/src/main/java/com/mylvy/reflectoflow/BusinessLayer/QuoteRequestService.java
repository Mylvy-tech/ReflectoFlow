package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;

import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface QuoteRequestService {

    Flux<QuoteRequResponseModel> getAllQuoteRequests();

    Mono<QuoteRequResponseModel> getQuoteRequestById(String id);

    Mono<QuoteRequResponseModel> createQuoteRequest(Mono<QuoteRequRequestModel> requestModel);

    Mono<QuoteRequResponseModel> updateQuoteRequest(String id, Mono<QuoteRequRequestModel> requestModel);

    Mono<Void> deleteQuoteRequest(String id);

    Flux<QuoteRequResponseModel> getByName(String name);

    Flux<QuoteRequResponseModel> getByEmail(String email);
}