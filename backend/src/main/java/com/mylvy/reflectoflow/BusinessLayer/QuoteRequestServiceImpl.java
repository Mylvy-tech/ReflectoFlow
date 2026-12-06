package com.mylvy.reflectoflow.BusinessLayer;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestIdentifier;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.Exceptions.ApplicationExceptions;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqRequestMapper;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class QuoteRequestServiceImpl implements QuoteRequestService {

    private final QuoteRequestRepository repository;
    private final QuoteReqRequestMapper requestMapper;
    private final QuoteReqResponseMapper responseMapper;
    private final TrackingLinkService trackingLinkService;

    public QuoteRequestServiceImpl(QuoteRequestRepository repository,
                                   QuoteReqRequestMapper requestMapper,
                                   QuoteReqResponseMapper responseMapper,
                                   TrackingLinkService trackingLinkService) {
        this.repository = repository;
        this.requestMapper = requestMapper;
        this.responseMapper = responseMapper;
        this.trackingLinkService = trackingLinkService;
    }



    @Override
    public Mono<QuoteRequResponseModel> createQuoteRequest(Mono<QuoteRequRequestModel> requestModel, String language) {
        return requestModel
                .map(this::cleanUp)
                .map(request -> {
                    QuoteRequest quoteRequest = requestMapper.toEntity(request, new QuoteRequestIdentifier());
                    quoteRequest.setStatus(QuoteRequestStatus.SUBMITTED);
                    quoteRequest.setRequestedAt(Instant.now());
                    quoteRequest.setLanguage(language);
                    return quoteRequest;
                })
                .flatMap(repository::save)
                // US-27: email a tracking link. This step never fails (see TrackingLinkService),
                // so the saved request is always returned.
                .flatMap(saved -> trackingLinkService.createAndSendLink(saved).thenReturn(saved))
                .map(responseMapper::toRespondModel);
    }



    // Removes extra spaces. An empty film preference means the Visitor wants advice, so it becomes null.
    private QuoteRequRequestModel cleanUp(QuoteRequRequestModel model) {
        model.setName(model.getName().trim());
        model.setEmail(model.getEmail().trim());
        model.setPhone(model.getPhone().trim());
        model.setStreet(model.getStreet().trim());
        model.setCity(model.getCity().trim());
        model.setProvince(model.getProvince().trim());
        model.setPostalCode(model.getPostalCode().trim());
        model.setDesiredFilm(blankToNull(model.getDesiredFilm()));
        model.setProjectDescription(blankToNull(model.getProjectDescription()));
        return model;
    }

    private String blankToNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}