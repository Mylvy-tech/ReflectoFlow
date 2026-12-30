package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException.Reason;
import com.mylvy.reflectoflow.PresentationLayer.ClientRequest.ClientRequestResponseModel;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

// US-11 (RFS-27), UC-01: a guest's requests are not copied to the account. They are found by email,
// so they appear as soon as the account exists. Only emails verified by Clerk count: without this,
// anyone could type someone else's email and read their requests.
@Service
public class ClientRequestServiceImpl implements ClientRequestService {

    private static final Logger log = LoggerFactory.getLogger(ClientRequestServiceImpl.class);

    private final QuoteRequestRepository quoteRequestRepository;
    private final ClerkInvitationClient clerk;

    public ClientRequestServiceImpl(QuoteRequestRepository quoteRequestRepository, ClerkInvitationClient clerk) {
        this.quoteRequestRepository = quoteRequestRepository;
        this.clerk = clerk;
    }

    @Override
    public Flux<ClientRequestResponseModel> getMyRequests(String clientUserId) {
        return verifiedEmails(clientUserId)
                // No verified email: nothing to look for (and SQL does not accept an empty IN list)
                .filter(emails -> !emails.isEmpty())
                .flatMapMany(quoteRequestRepository::findAllByEmails)
                .map(this::toModel);
    }

    private Mono<List<String>> verifiedEmails(String clientUserId) {
        return clerk.findVerifiedEmails(clientUserId)
                .map(emails -> emails.stream().map(ClientQuoteServiceImpl::normalize).distinct().toList())
                .onErrorMap(error -> {
                    log.error("The Clerk account {} could not be checked", clientUserId, error);
                    return new ClientQuoteException(Reason.REQUESTS_UNAVAILABLE);
                });
    }

    private ClientRequestResponseModel toModel(QuoteRequest request) {
        return new ClientRequestResponseModel(request.getQuoteRequestIdentifier().getQuoteRequestId(),
                request.getRequestedAt(), request.getRequestedProjectType().name(), request.getStatus().name());
    }
}
