package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.NewQuoteRequestResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;

import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface QuoteRequestService {



    Mono<QuoteRequResponseModel> createQuoteRequest(Mono<QuoteRequRequestModel> requestModel);

    Flux<NewQuoteRequestResponseModel> getNewQuoteRequests();

}