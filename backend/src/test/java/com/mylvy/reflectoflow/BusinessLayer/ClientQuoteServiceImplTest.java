package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestIdentifier;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException.Reason;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// US-18 (RFS-19): the rules of the approval, without a database. The transaction (AC 5) is tested with H2
// in ClientQuoteApprovalIntegrationTest.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClientQuoteServiceImplTest {

    private static final int QUOTE_ID = 56;
    private static final int EVALUATION_ID = 34;
    private static final int REQUEST_ID = 12;
    private static final String CLIENT = "user_client";
    private static final Instant NOW = Instant.parse("2026-12-21T15:00:00Z");

    @Mock QuoteRepository quoteRepository;
    @Mock QuoteLineRepository quoteLineRepository;
    @Mock SiteEvaluationRepository siteEvaluationRepository;
    @Mock QuoteRequestRepository quoteRequestRepository;
    @Mock ClerkInvitationClient clerk;
    @Mock ProjectService projectService;

    private ClientQuoteServiceImpl service;

    @BeforeEach
    void setUp() {
        // The transaction is not under test here: it simply runs what it is given
        TransactionalOperator transactions = mock(TransactionalOperator.class);
        when(transactions.transactional(any(Mono.class))).thenAnswer(call -> call.getArgument(0));
        service = new ClientQuoteServiceImpl(quoteRepository, quoteLineRepository, siteEvaluationRepository,
                quoteRequestRepository, clerk, projectService, transactions, Clock.fixed(NOW, ZoneOffset.UTC));

        QuoteRequest request = new QuoteRequest();
        request.setId(REQUEST_ID);
        request.setEmail("client@example.org");
        request.setQuoteRequestIdentifier(new QuoteRequestIdentifier("request-12"));
        when(siteEvaluationRepository.findById(EVALUATION_ID)).thenReturn(Mono.just(evaluation()));
        when(quoteRequestRepository.findById(REQUEST_ID)).thenReturn(Mono.just(request));
        when(quoteLineRepository.findAllByQuoteId(QUOTE_ID)).thenReturn(Flux.empty());
        when(clerk.findVerifiedEmails(CLIENT)).thenReturn(Mono.just(List.of(" CLIENT@example.org ")));
    }

    // AC 1. Fails if the job is not created for this quote and this request.
    @Test
    void approve_acceptsTheQuote_thenCreatesTheJob() {
        quoteIs("SENT", NOW.plusSeconds(3600));
        when(quoteRepository.markAccepted(QUOTE_ID, NOW)).thenReturn(Mono.just(1));
        when(projectService.createInstallationJob("56", "request-12")).thenReturn(Mono.empty());

        StepVerifier.create(service.approve(QUOTE_ID, CLIENT)).expectNextCount(1).verifyComplete();

        verify(projectService).createInstallationJob("56", "request-12");
    }

    // AC 3. Fails if an expired quote is accepted or not marked EXPIRED. The expiry instant itself is too late.
    @Test
    void approve_atTheExpiryInstant_marksTheQuoteExpired() {
        quoteIs("SENT", NOW);
        when(quoteRepository.markExpired(QUOTE_ID, NOW)).thenReturn(Mono.just(1));

        StepVerifier.create(service.approve(QUOTE_ID, CLIENT))
                .expectErrorMatches(error -> reasonOf(error) == Reason.EXPIRED)
                .verify();

        verify(quoteRepository).markExpired(QUOTE_ID, NOW);
        verify(quoteRepository, never()).markAccepted(anyInt(), any());
        verify(projectService, never()).createInstallationJob(anyString(), anyString());
    }

    // AC 4. Fails if an answered quote is updated again or gets a second job.
    @Test
    void approve_anAcceptedQuote_changesNothing() {
        quoteIs("ACCEPTED", NOW.plusSeconds(3600));

        StepVerifier.create(service.approve(QUOTE_ID, CLIENT))
                .expectErrorMatches(error -> reasonOf(error) == Reason.NOT_OPEN)
                .verify();

        verify(quoteRepository, never()).markAccepted(anyInt(), any());
        verify(projectService, never()).createInstallationJob(anyString(), anyString());
    }

    // AC 5. Fails if a job failure reaches the Client as a crash instead of "try again later".
    @Test
    void approve_whenTheJobFails_asksTheClientToTryLater() {
        quoteIs("SENT", NOW.plusSeconds(3600));
        when(quoteRepository.markAccepted(QUOTE_ID, NOW)).thenReturn(Mono.just(1));
        when(projectService.createInstallationJob("56", "request-12"))
                .thenReturn(Mono.error(new IllegalStateException("database down")));

        StepVerifier.create(service.approve(QUOTE_ID, CLIENT))
                .expectErrorMatches(error -> reasonOf(error) == Reason.TRY_LATER)
                .verify();
    }

    // AC 6. Fails if a Client whose verified emails do not include the request's email gets the quote.
    @Test
    void getQuote_ofAnotherClient_isDenied() {
        quoteIs("SENT", NOW.plusSeconds(3600));
        when(clerk.findVerifiedEmails("user_other")).thenReturn(Mono.just(List.of("other@example.org")));

        StepVerifier.create(service.getQuote(QUOTE_ID, "user_other"))
                .expectErrorMatches(error -> reasonOf(error) == Reason.ACCESS_DENIED)
                .verify();
    }

    // When Clerk cannot be reached, nobody is let in and the Client is asked to try again
    @Test
    void getQuote_whenClerkIsDown_asksTheClientToTryLater() {
        quoteIs("SENT", NOW.plusSeconds(3600));
        when(clerk.findVerifiedEmails(CLIENT)).thenReturn(Mono.error(ClerkInvitationException.temporary("down")));

        StepVerifier.create(service.getQuote(QUOTE_ID, CLIENT))
                .expectErrorMatches(error -> reasonOf(error) == Reason.TRY_LATER)
                .verify();
    }

    private void quoteIs(String status, Instant expiresAt) {
        QuoteEntity quote = new QuoteEntity();
        quote.setId(QUOTE_ID);
        quote.setSiteEvaluationId(EVALUATION_ID);
        quote.setStatus(status);
        quote.setSentAt(expiresAt.minusSeconds(30L * 24 * 3600));
        quote.setExpiresAt(expiresAt);
        when(quoteRepository.findById(QUOTE_ID)).thenReturn(Mono.just(quote));
    }

    private static SiteEvaluation evaluation() {
        return new SiteEvaluation(EVALUATION_ID, REQUEST_ID, 1, NOW, NOW, NOW, null, null, null, null, null);
    }

    private static Reason reasonOf(Throwable error) {
        return error instanceof ClientQuoteException clientError ? clientError.reason() : null;
    }
}
