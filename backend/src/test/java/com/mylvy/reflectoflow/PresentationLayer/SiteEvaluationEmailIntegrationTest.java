package com.mylvy.reflectoflow.PresentationLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///site_evaluation_email_test;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class SiteEvaluationEmailIntegrationTest {

    private static final String REQUEST_ID = "request-email";
    private static final String ASSIGN_URI = "/api/owner/quote-requests/" + REQUEST_ID + "/site-evaluation";

    @Autowired
    private ApplicationContext context;

    @Autowired
    private QuoteRequestRepository quoteRequests;

    @Autowired
    private SubcontractorRepository subcontractors;

    @Autowired
    private SiteEvaluationRepository siteEvaluations;

    @Autowired
    private SubcontractorNotificationRepository notifications;

    @MockitoBean
    private EmailSender emailSender;

    private WebTestClient owner;
    private int camilleId;
    private int julesId;
    private Instant tomorrowNine;

    @BeforeEach
    void setUp() {
        owner = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .build()
                .mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + Role.OWNER.name())));
        notifications.deleteAll().block();
        siteEvaluations.deleteAll().block();
        quoteRequests.deleteAll().block();
        subcontractors.deleteAll().block();
        quoteRequests.save(TestData.entity(REQUEST_ID)).block();
        camilleId = saveSubcontractor("Camille Martin", "camille@example.com");
        julesId = saveSubcontractor("Jules Tremblay", "jules@example.com");
        tomorrowNine = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.empty());
    }

    private int saveSubcontractor(String name, String email) {
        return subcontractors.save(new Subcontractor(
                null, name, email, "5145550100", true, "user_" + email, InvitationStatus.SENT, "inv_" + email)).block().id();
    }

    private WebTestClient.ResponseSpec send(WebTestClient.RequestBodySpec request, int subcontractorId, Instant startsAt) {
        return request.contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"subcontractorId\":" + subcontractorId + ",\"startsAt\":\"" + startsAt + "\"}")
                .exchange();
    }

    private EmailMessage sentEmail() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(captor.capture());
        return captor.getValue();
    }

    @Test
    void anAssignment_emailsTheSubcontractor_withTheAddress() {
        send(owner.post().uri(ASSIGN_URI), camilleId, tomorrowNine).expectStatus().isCreated();

        EmailMessage email = sentEmail();
        assertThat(email.to()).isEqualTo("camille@example.com");
        assertThat(email.text()).contains("Bonjour Camille Martin,").contains("123 Rue Principale, Chambly, QC J3L 1A1");
    }

    @Test
    void aFailedEmail_keepsTheAssignmentSaved() {
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.error(new IllegalStateException("Resend is down")));

        send(owner.post().uri(ASSIGN_URI), camilleId, tomorrowNine).expectStatus().isCreated();

        assertThat(quoteRequests.findQuoteRequestByQuoteRequestId(REQUEST_ID).block().getStatus())
                .isEqualTo(QuoteRequestStatus.EVALUATION_SCHEDULED);
        assertThat(siteEvaluations.count().block()).isEqualTo(1);
    }

    @Test
    void aReassignment_emailsTheNewSubcontractor_andAMoveDoesNot() {
        send(owner.post().uri(ASSIGN_URI), camilleId, tomorrowNine).expectStatus().isCreated();
        int evaluationId = siteEvaluations.findAll().blockFirst().id();
        String changeUri = "/api/owner/site-evaluations/" + evaluationId;

        send(owner.put().uri(changeUri), camilleId, tomorrowNine.plus(1, ChronoUnit.DAYS)).expectStatus().isOk();
        send(owner.put().uri(changeUri), julesId, tomorrowNine.plus(1, ChronoUnit.DAYS)).expectStatus().isOk();

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender, times(2)).send(captor.capture());
        assertThat(captor.getAllValues()).extracting(EmailMessage::to)
                .containsExactly("camille@example.com", "jules@example.com");
    }
}
