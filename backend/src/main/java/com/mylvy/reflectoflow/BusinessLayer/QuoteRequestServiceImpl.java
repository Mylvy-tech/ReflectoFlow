package com.mylvy.reflectoflow.BusinessLayer;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestIdentifier;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.Exceptions.ApplicationExceptions;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqRequestMapper;
import com.mylvy.reflectoflow.MappingLayer.QuoteRequest.QuoteReqResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.NewQuoteRequestResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class QuoteRequestServiceImpl implements QuoteRequestService {

    private final QuoteRequestRepository repository;
    private final QuoteReqRequestMapper requestMapper;
    private final QuoteReqResponseMapper responseMapper;
    private final TrackingLinkService trackingLinkService;
    private final TransactionalOperator transactionalOperator;

    public QuoteRequestServiceImpl(QuoteRequestRepository repository,
                                   QuoteReqRequestMapper requestMapper,
                                   QuoteReqResponseMapper responseMapper,
                                   TrackingLinkService trackingLinkService,
                                   TransactionalOperator transactionalOperator) {
        this.repository = repository;
        this.requestMapper = requestMapper;
        this.responseMapper = responseMapper;
        this.trackingLinkService = trackingLinkService;
        this.transactionalOperator = transactionalOperator;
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
                // US-27, one transaction: the request and its tracking link are saved together, or not
                // at all. If the link cannot be saved, the request is cancelled too, so the Visitor gets
                // an error and can send the form again without making a duplicate.
                .flatMap(quoteRequest -> repository.save(quoteRequest)
                        .flatMap(saved -> trackingLinkService.createLink(saved)
                                .map(token -> new SavedRequest(saved, token)))
                        .as(transactionalOperator::transactional))
                // After the commit: email the link. This step never fails (a failed email is logged),
                // and the database connection is not held while Resend answers.
                .flatMap(result -> trackingLinkService.sendLink(result.quoteRequest(), result.token())
                        .thenReturn(result.quoteRequest()))
                .map(responseMapper::toRespondModel);
    }

    @Override
    public Flux<NewQuoteRequestResponseModel> getNewQuoteRequests() {
        return repository.findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus.SUBMITTED)
                .map(responseMapper::toNewQuoteRequestModel);
    }

    @Override
    public Mono<NewQuoteRequestResponseModel> getNewQuoteRequest(String quoteRequestId) {
        return repository.findQuoteRequestByQuoteRequestId(quoteRequestId)
                .filter(quoteRequest -> quoteRequest.getStatus() == QuoteRequestStatus.SUBMITTED)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("New quote request not found: " + quoteRequestId)))
                .map(responseMapper::toNewQuoteRequestModel);
    }

    @Override
    public Mono<QuoteRequest> findQuoteRequest(int id) {
        return repository.findById(id);
    }

    @Override
    public Flux<QuoteRequest> findQuoteRequests(List<Integer> ids) {
        return repository.findAllById(ids);
    }

    // The saved request and the token of its link, kept together until the email is sent
    private record SavedRequest(QuoteRequest quoteRequest, String token) {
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
