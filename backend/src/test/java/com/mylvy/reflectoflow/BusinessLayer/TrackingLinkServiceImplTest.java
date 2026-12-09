package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.DataLayer.trackingLink.TrackingLink;
import com.mylvy.reflectoflow.DataLayer.trackingLink.TrackingLinkRepository;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.Exceptions.Exceptions.NotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.TrackingLinkExpiredException;
import com.mylvy.reflectoflow.MappingLayer.Tracking.TrackingResponseMapper;
import com.mylvy.reflectoflow.TestData;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.ResourceBundleMessageSource;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class TrackingLinkServiceImplTest {

    private static final int VALIDITY_DAYS = 90;

    @Mock
    private TrackingLinkRepository trackingLinkRepository;

    @Mock
    private QuoteRequestRepository quoteRequestRepository;

    @Mock
    private EmailSender emailSender;

    // Real token service: the tests check the real hash
    private final TrackingTokenService tokenService = new TrackingTokenService();

    private TrackingLinkServiceImpl service;

    @BeforeEach
    void setUp() {
        // The real messages.properties / messages_fr.properties, so the tests also check the texts
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);

        service = new TrackingLinkServiceImpl(
                trackingLinkRepository,
                quoteRequestRepository,
                tokenService,
                emailSender,
                messages,
                Mappers.getMapper(TrackingResponseMapper.class),
                "http://localhost:5173",
                VALIDITY_DAYS);
    }

    private void saveWorks() {
        when(trackingLinkRepository.save(any(TrackingLink.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    }

    private TrackingLink savedLink() {
        ArgumentCaptor<TrackingLink> captor = ArgumentCaptor.forClass(TrackingLink.class);
        verify(trackingLinkRepository).save(captor.capture());
        return captor.getValue();
    }

    private EmailMessage sentEmail() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(captor.capture());
        return captor.getValue();
    }

    // ---------- createLink ----------

    // AC 5. Fails if the token is stored instead of its hash, if the stored hash does not belong to
    // the returned token (the emailed link would not work), or if the link is for another request.
    @Test
    void createLink_savesOnlyTheHash_andReturnsTheToken() {
        saveWorks();

        StepVerifier.create(service.createLink(TestData.entity("public-1")))
                .assertNext(token -> {
                    TrackingLink link = savedLink();
                    assertThat(link.getQuoteRequestId()).isEqualTo("public-1");
                    assertThat(link.getTokenHash()).isEqualTo(tokenService.hash(token)).isNotEqualTo(token);
                })
                .verifyComplete();
    }

    // Fails if the link does not last the configured number of days
    @Test
    void createLink_expiresAfterTheConfiguredDays() {
        saveWorks();
        Instant before = Instant.now();

        StepVerifier.create(service.createLink(TestData.entity("public-1"))).expectNextCount(1).verifyComplete();

        Instant after = Instant.now();
        TrackingLink link = savedLink();
        assertThat(link.getExpiresAt())
                .isBetween(before.plus(Duration.ofDays(VALIDITY_DAYS)), after.plus(Duration.ofDays(VALIDITY_DAYS)));
        assertThat(link.getCreatedAt()).isBetween(before, after);
    }

    // Review of PR #8. Fails if a database error is hidden: the caller must get it, so the
    // transaction cancels the request too and no email is sent with a link that does not work.
    @Test
    void createLink_fails_whenTheLinkCannotBeSaved() {
        when(trackingLinkRepository.save(any(TrackingLink.class))).thenReturn(Mono.error(new RuntimeException("db")));

        StepVerifier.create(service.createLink(TestData.entity("public-1")))
                .expectErrorMessage("db")
                .verify();

        verify(emailSender, never()).send(any());
    }

    // ---------- sendLink ----------

    // AC 1. Fails if no email is sent, if it goes to the wrong address, or if its link does not
    // carry the token (the Visitor could not open the request).
    @Test
    void sendLink_emailsTheLinkWithTheToken_toTheVisitor() {
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.empty());

        StepVerifier.create(service.sendLink(TestData.entity("public-1"), "the-token")).verifyComplete();

        EmailMessage email = sentEmail();
        assertThat(email.to()).isEqualTo("marie@example.com");
        assertThat(email.text()).contains("http://localhost:5173/track/the-token");
    }

    // DoD: emails in the Client's language. Fails if the language is ignored. The French check of
    // "l'a" also fails if the apostrophes in messages_fr.properties are not doubled.
    @Test
    void sendLink_writesTheEmailInTheVisitorsLanguage() {
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.empty());
        QuoteRequest english = TestData.entity("public-en");
        english.setLanguage("en");

        StepVerifier.create(service.sendLink(english, "token-en")).verifyComplete();
        StepVerifier.create(service.sendLink(TestData.entity("public-fr"), "token-fr")).verifyComplete();

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender, times(2)).send(captor.capture());
        EmailMessage inEnglish = captor.getAllValues().get(0);
        EmailMessage inFrench = captor.getAllValues().get(1);
        assertThat(inEnglish.subject()).isEqualTo("Follow your quote request - Reflecto Prestige");
        assertThat(inEnglish.text()).contains("Hello Marie Tremblay", "public-en", "90 days");
        assertThat(inFrench.subject()).isEqualTo("Suivez votre demande de soumission - Reflecto Prestige");
        assertThat(inFrench.text()).contains("Bonjour Marie Tremblay", "public-fr", "90 jours", "l'a");
    }

    // DoD: a failed email is logged and does not cancel the action. Fails if the error escapes
    // (the Visitor would get an error although the request and its link are saved).
    @Test
    void sendLink_completesWithoutError_whenTheEmailFails() {
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.error(new RuntimeException("Resend is down")));

        StepVerifier.create(service.sendLink(TestData.entity("public-1"), "the-token")).verifyComplete();
    }

    // ---------- getTrackedRequest ----------

    // AC 2. Fails if the token is not hashed before the search, or if the wrong request is read.
    @Test
    void getTrackedRequest_findsTheLinkByTheHash_andReturnsItsRequest() {
        TrackingLink link = new TrackingLink(1, "public-1", tokenService.hash("my-token"),
                Instant.now().plus(Duration.ofDays(1)), Instant.now());
        when(trackingLinkRepository.findByTokenHash(tokenService.hash("my-token"))).thenReturn(Mono.just(link));
        when(quoteRequestRepository.findByQuoteRequestIdentifier_QuoteRequestId("public-1"))
                .thenReturn(Mono.just(TestData.entity("public-1")));

        StepVerifier.create(service.getTrackedRequest("my-token"))
                .assertNext(response -> {
                    assertThat(response.getQuoteRequestId()).isEqualTo("public-1");
                    assertThat(response.getStatus()).isEqualTo(QuoteRequestStatus.SUBMITTED);
                    assertThat(response.getProjectType()).isEqualTo(RequestedProjectType.RESIDENTIAL);
                    assertThat(response.getRequestedAt()).isEqualTo(TestData.REQUESTED_AT);
                })
                .verifyComplete();
    }

    // AC 4. Fails if an unknown token gives anything else than "not found"
    @Test
    void getTrackedRequest_failsWithNotFound_forAnUnknownToken() {
        when(trackingLinkRepository.findByTokenHash(any())).thenReturn(Mono.empty());

        StepVerifier.create(service.getTrackedRequest("unknown"))
                .expectError(NotFoundException.class)
                .verify();
    }

    // AC 3. Fails if an expired link still shows the request
    @Test
    void getTrackedRequest_failsWithExpired_andReadsNoRequest_whenTheLinkIsTooOld() {
        TrackingLink expired = new TrackingLink(1, "public-1", tokenService.hash("old-token"),
                Instant.now().minusSeconds(1), Instant.now().minus(Duration.ofDays(91)));
        when(trackingLinkRepository.findByTokenHash(tokenService.hash("old-token"))).thenReturn(Mono.just(expired));

        StepVerifier.create(service.getTrackedRequest("old-token"))
                .expectError(TrackingLinkExpiredException.class)
                .verify();

        verify(quoteRequestRepository, never()).findByQuoteRequestIdentifier_QuoteRequestId(any());
    }
}
