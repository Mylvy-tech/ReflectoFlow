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

    public QuoteRequestServiceImpl(QuoteRequestRepository repository,
                                   QuoteReqRequestMapper requestMapper,
                                   QuoteReqResponseMapper responseMapper) {
        this.repository = repository;
        this.requestMapper = requestMapper;
        this.responseMapper = responseMapper;
    }

    @Override
    public Flux<QuoteRequResponseModel> getAllQuoteRequests() {
        return repository.findAll()
                .map(responseMapper::toRespondModel);
    }

    @Override
    public Mono<QuoteRequResponseModel> getQuoteRequestById(String id) {
        return repository.findQuoteRequestByQuoteRequestId(id)
                .switchIfEmpty(ApplicationExceptions.quoteRequestNotFound(id))
                .map(responseMapper::toRespondModel);
    }

    @Override
    public Mono<QuoteRequResponseModel> createQuoteRequest(Mono<QuoteRequRequestModel> requestModel) {
        return requestModel
                .map(this::cleanUp)
                .map(request -> {
                    QuoteRequest quoteRequest = requestMapper.toEntity(request, new QuoteRequestIdentifier());
                    quoteRequest.setStatus(QuoteRequestStatus.SUBMITTED);
                    quoteRequest.setRequestedAt(Instant.now());
                    return quoteRequest;
                })
                .flatMap(repository::save)
                .map(responseMapper::toRespondModel);
    }

    @Override
    public Mono<QuoteRequResponseModel> updateQuoteRequest(String id, Mono<QuoteRequRequestModel> requestModel) {
        return repository.findQuoteRequestByQuoteRequestId(id)
                .switchIfEmpty(ApplicationExceptions.quoteRequestNotFound(id))
                .flatMap(existing -> requestModel
                        .map(this::cleanUp)
                        .map(request -> {
                            // Same ids, status and date: only the data sent by the Visitor changes
                            QuoteRequest updated = requestMapper.toEntity(request, existing.getQuoteRequestIdentifier());
                            updated.setId(existing.getId());
                            updated.setStatus(existing.getStatus());
                            updated.setRequestedAt(existing.getRequestedAt());
                            return updated;
                        }))
                .flatMap(repository::save)
                .map(responseMapper::toRespondModel);
    }

    @Override
    public Mono<Void> deleteQuoteRequest(String id) {
        return repository.findQuoteRequestByQuoteRequestId(id)
                .switchIfEmpty(ApplicationExceptions.quoteRequestNotFound(id))
                .flatMap(repository::delete);
    }

    @Override
    public Flux<QuoteRequResponseModel> getByName(String name) {
        return repository.findAllByName(name)
                .map(responseMapper::toRespondModel);
    }

    @Override
    public Flux<QuoteRequResponseModel> getByEmail(String email) {
        return repository.findAllByEmail(email)
                .map(responseMapper::toRespondModel);
    }

    // Removes extra spaces. An empty film preference means the Visitor wants advice, so it becomes null.
    private QuoteRequRequestModel cleanUp(QuoteRequRequestModel model) {
        model.setName(model.getName().trim());
        model.setEmail(model.getEmail().trim());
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