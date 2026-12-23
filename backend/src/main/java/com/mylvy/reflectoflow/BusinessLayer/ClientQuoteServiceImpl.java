package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException.Reason;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.ClientQuote.ClientQuoteResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingQuoteLineModel;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

// US-18 (RFS-19), UC-03 scenario A: a signed-in Client approves their sent quote.
@Service
public class ClientQuoteServiceImpl implements ClientQuoteService {

    private static final Logger log = LoggerFactory.getLogger(ClientQuoteServiceImpl.class);

    static final String SENT = "SENT";
    // A Client only ever sees a quote that was sent to them, never a draft
    static final Set<String> VISIBLE_TO_CLIENT = Set.of(SENT, "ACCEPTED", "EXPIRED");

    private final QuoteRepository quoteRepository;
    private final QuoteLineRepository quoteLineRepository;
    private final SiteEvaluationRepository siteEvaluationRepository;
    private final QuoteRequestRepository quoteRequestRepository;
    private final ClerkInvitationClient clerk;
    private final ProjectService projectService;
    private final TransactionalOperator transactionalOperator;
    private final Clock clock;

    public ClientQuoteServiceImpl(QuoteRepository quoteRepository,
                                  QuoteLineRepository quoteLineRepository,
                                  SiteEvaluationRepository siteEvaluationRepository,
                                  QuoteRequestRepository quoteRequestRepository,
                                  ClerkInvitationClient clerk,
                                  ProjectService projectService,
                                  TransactionalOperator transactionalOperator,
                                  Clock clock) {
        this.quoteRepository = quoteRepository;
        this.quoteLineRepository = quoteLineRepository;
        this.siteEvaluationRepository = siteEvaluationRepository;
        this.quoteRequestRepository = quoteRequestRepository;
        this.clerk = clerk;
        this.projectService = projectService;
        this.transactionalOperator = transactionalOperator;
        this.clock = clock;
    }

    @Override
    public Mono<ClientQuoteResponseModel> getQuote(int quoteId, String clientUserId) {
        return ownedQuote(quoteId, clientUserId)
                .flatMap(owned -> toModel(owned.quote()));
    }

    @Override
    public Mono<SiteAddress> installationAddressForAcceptedQuote(int quoteId, String clientUserId) {
        return ownedQuote(quoteId, clientUserId)
                .filter(owned -> "ACCEPTED".equals(owned.quote().getStatus()))
                .map(owned -> owned.request().getServiceAddress());
    }

    @Override
    public Mono<ClientQuoteResponseModel> approve(int quoteId, String clientUserId) {
        return ownedQuote(quoteId, clientUserId)
                .flatMap(owned -> {
                    QuoteEntity quote = owned.quote();
                    Instant now = clock.instant();
                    // AC 4: an answered or withdrawn quote does not change, and no second job is created
                    if (!SENT.equals(quote.getStatus())) {
                        return Mono.error(new ClientQuoteException(Reason.NOT_OPEN));
                    }
                    // AC 3: too late, the quote becomes EXPIRED and the approval is refused
                    if (!quote.getExpiresAt().isAfter(now)) {
                        return quoteRepository.markExpired(quoteId, now)
                                .then(Mono.error(new ClientQuoteException(Reason.EXPIRED)));
                    }
                    return acceptAndCreateJob(quote, owned.request(), now);
                })
                .then(Mono.defer(() -> quoteRepository.findById(quoteId)))
                .flatMap(this::toModel);
    }

    // AC 1 and AC 5: the quote becomes ACCEPTED and the installation job is created in one transaction.
    // If the job cannot be created, the transaction is undone and the quote stays SENT.
    private Mono<Void> acceptAndCreateJob(QuoteEntity quote, QuoteRequest request, Instant now) {
        String publicRequestId = request.getQuoteRequestIdentifier().getQuoteRequestId();
        return quoteRepository.markAccepted(quote.getId(), now)
                .flatMap(updated -> updated == 0
                        // Another tab approved it a moment ago, or it just expired (AC 4)
                        ? Mono.<Void>error(new ClientQuoteException(Reason.NOT_OPEN))
                        : projectService.createInstallationJob(String.valueOf(quote.getId()), publicRequestId))
                .as(transactionalOperator::transactional)
                .onErrorMap(error -> !(error instanceof ClientQuoteException), error -> {
                    log.error("Quote {} could not be approved: the installation job was not created", quote.getId(), error);
                    return new ClientQuoteException(Reason.TRY_LATER);
                });
    }

    // AC 6: the quote must have been sent, and its request's email must be one of the Client's verified emails
    private Mono<OwnedQuote> ownedQuote(int quoteId, String clientUserId) {
        return quoteRepository.findById(quoteId)
                .filter(quote -> VISIBLE_TO_CLIENT.contains(quote.getStatus()))
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Quote not found: " + quoteId)))
                .flatMap(quote -> siteEvaluationRepository.findById(quote.getSiteEvaluationId())
                        .flatMap(evaluation -> quoteRequestRepository.findById(evaluation.quoteRequestId()))
                        .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Quote not found: " + quoteId)))
                        .flatMap(request -> verifiedEmails(clientUserId)
                                .flatMap(emails -> emails.contains(normalize(request.getEmail()))
                                        ? Mono.just(new OwnedQuote(quote, request))
                                        : Mono.error(new ClientQuoteException(Reason.ACCESS_DENIED)))));
    }

    // The Client's verified emails from Clerk, compared without case or spaces
    @Override
    public Mono<Set<String>> verifiedEmails(String clientUserId) {
        return clerk.findVerifiedEmails(clientUserId)
                .map(emails -> emails.stream().map(ClientQuoteServiceImpl::normalize)
                        .filter(email -> !email.isBlank()).collect(java.util.stream.Collectors.toSet()))
                .onErrorMap(error -> {
                    log.error("The Clerk account {} could not be checked", clientUserId, error);
                    return new ClientQuoteException(Reason.TRY_LATER);
                });
    }

    static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private Mono<ClientQuoteResponseModel> toModel(QuoteEntity quote) {
        Mono<Boolean> scheduled = "ACCEPTED".equals(quote.getStatus())
                ? projectService.findInstallationJob(quote.getId())
                        .map(job -> job.status() == ProjectStatus.SCHEDULED)
                        .defaultIfEmpty(false)
                : Mono.just(false);
        return quoteLineRepository.findAllByQuoteId(quote.getId())
                .map(line -> new TrackingQuoteLineModel(line.getFilmType(), line.getAreaSqm(),
                        line.getPricePerSqm(), line.getLineTotal()))
                .collectList()
                .zipWith(scheduled, (lines, booked) -> new ClientQuoteResponseModel(
                        quote.getId(), quote.getStatus(), lines, quote.getLabourAmount(), quote.getSubtotal(),
                        quote.getGstAmount(), quote.getQstAmount(), quote.getTotalAmount(),
                        quote.getSentAt(), quote.getExpiresAt(), quote.getRespondedAt(), booked));
    }

    record OwnedQuote(QuoteEntity quote, QuoteRequest request) {
    }
}
