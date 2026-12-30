package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException.Reason;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// US-11 (RFS-27): the two cases where the database must not be asked.
// Which requests are returned is tested with H2 in ClientRequestIntegrationTest.
@ExtendWith(MockitoExtension.class)
class ClientRequestServiceImplTest {

    private static final String CLIENT = "user_client";

    @Mock QuoteRequestRepository quoteRequestRepository;
    @Mock ClerkInvitationClient clerk;
    @InjectMocks ClientRequestServiceImpl service;

    // Fails if an account whose email is not verified yet makes the page crash or shows requests
    @Test
    void withoutAVerifiedEmail_thereAreNoRequests() {
        when(clerk.findVerifiedEmails(CLIENT)).thenReturn(Mono.just(List.of()));

        StepVerifier.create(service.getMyRequests(CLIENT)).verifyComplete();

        verifyNoInteractions(quoteRequestRepository);
    }

    // Fails if a Clerk outage looks like "you have no requests"
    @Test
    void whenClerkIsDown_theClientIsAskedToTryLater() {
        when(clerk.findVerifiedEmails(CLIENT))
                .thenReturn(Mono.error(ClerkInvitationException.temporary("Clerk is down")));

        StepVerifier.create(service.getMyRequests(CLIENT))
                .verifyErrorSatisfies(error -> assertThat(((ClientQuoteException) error).reason())
                        .isEqualTo(Reason.REQUESTS_UNAVAILABLE));

        verifyNoInteractions(quoteRequestRepository);
    }
}
