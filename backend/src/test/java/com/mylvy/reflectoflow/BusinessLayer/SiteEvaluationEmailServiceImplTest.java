package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.ResourceBundleMessageSource;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class SiteEvaluationEmailServiceImplTest {

    private static final Instant MONDAY_TWO_PM_IN_MONTREAL = Instant.parse("2026-12-14T19:00:00Z");

    @Mock
    private EmailSender emailSender;

    private SiteEvaluationEmailServiceImpl service;

    private final Subcontractor camille = new Subcontractor(
            7, "Camille Martin", "camille@example.com", "5145550100", true, "user_camille", InvitationStatus.SENT, "inv_7");

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        service = new SiteEvaluationEmailServiceImpl(emailSender, messages, "America/Toronto", "https://reflecto.example.com");
    }

    private QuoteRequest request() {
        return TestData.entity("request-1");
    }

    private EmailMessage sentEmail() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(captor.capture());
        return captor.getValue();
    }

    @Test
    void theEmail_tellsTheSubcontractorWhereAndWhen_inFrenchThenInEnglish() {
        when(emailSender.send(any())).thenReturn(Mono.empty());

        StepVerifier.create(service.sendAssignment(camille, request(), 5, MONDAY_TWO_PM_IN_MONTREAL)).verifyComplete();

        EmailMessage email = sentEmail();
        assertThat(email.to()).isEqualTo("camille@example.com");
        assertThat(email.subject()).isEqualTo(
                "Nouvelle évaluation de chantier - Reflecto Prestige / New site evaluation - Reflecto Prestige");
        assertThat(email.text())
                .startsWith("Bonjour Camille Martin,")
                .contains("Adresse : 123 Rue Principale, Chambly, QC J3L 1A1")
                .contains("lundi 14 décembre 2026")
                .contains("14 h 00")
                .contains("Hello Camille Martin,")
                .contains("Address: 123 Rue Principale, Chambly, QC J3L 1A1")
                .contains("Monday, December 14, 2026")
                .contains("https://reflecto.example.com/subcontractor/work/5");
        assertThat(email.text().indexOf("Bonjour")).isLessThan(email.text().indexOf("Hello"));
    }

    @Test
    void aFailedEmail_isLogged_andDoesNotFailTheAssignment() {
        when(emailSender.send(any())).thenReturn(Mono.error(new IllegalStateException("Resend is down")));

        StepVerifier.create(service.sendAssignment(camille, request(), 5, MONDAY_TWO_PM_IN_MONTREAL)).verifyComplete();
    }

    @Test
    void theOwnerDisconnecting_doesNotCancelTheEmailBeingSent() {
        AtomicBoolean sendCancelled = new AtomicBoolean();
        when(emailSender.send(any())).thenReturn(Mono.<Void>never().doOnCancel(() -> sendCancelled.set(true)));

        service.sendAssignment(camille, request(), 5, MONDAY_TWO_PM_IN_MONTREAL).subscribe().dispose();

        assertThat(sendCancelled).isFalse();
    }
}
