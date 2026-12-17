package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "app.quote.validity-days=30")
@ActiveProfiles("test")
class QuoteServiceIntegrationTest {
    @Autowired DatabaseClient db;
    @Autowired QuoteService service;
    @Autowired QuoteRepository quotes;
    @MockitoBean EmailSender email;

    @Test
    void onlyAssignedSubcontractorCanPublishOnceEvenWhenEmailFails() {
        db.sql("""
                INSERT INTO quote_requests (id,quote_request_id,name,email,phone,street,city,province,
                    postal_code,project_type,requested_window_count,requested_at,status)
                VALUES (501,'request501','Marie','client@example.org','5145551234','Main','Montreal',
                    'QC','H1A 1A1','RESIDENTIAL',1,NOW(),'EVALUATION_SCHEDULED')
                """).then().block();
        db.sql("""
                INSERT INTO subcontractors (id,clerk_user_id,full_name,email,phone,active,invitation_status)
                VALUES (501,'assigned','Alex','alex@example.org','5145551235',TRUE,'PENDING')
                """).then().block();
        db.sql("""
                INSERT INTO site_evaluations (id,quote_request_id,subcontractor_id,starts_at,ends_at,assigned_at,status)
                VALUES (501,501,501,'2026-01-01 09:00:00','2026-01-01 10:00:00',NOW(),'COMPLETED')
                """).then().block();
        db.sql("""
                INSERT INTO windows (id,site_evaluation_id,width_cm,height_cm,quantity,film_type)
                VALUES (501,501,100,100,1,'SOLAR')
                """).then().block();
        db.sql("""
                INSERT INTO quotes (id,site_evaluation_id,material_amount,labour_amount,subtotal,
                    gst_amount,qst_amount,total_amount,labour_hours,hourly_rate)
                VALUES (501,501,60,40,100,5,9.98,114.98,1,40)
                """).then().block();
        db.sql("""
                INSERT INTO quote_lines (quote_id,window_id,film_type,area_sqm,price_per_sqm,line_total)
                VALUES (501,501,'SOLAR',1,60,60)
                """).then().block();

        var draft = service.review(501, "assigned").block();
        assertThat(draft.lines()).singleElement().satisfies(line ->
                assertThat(line.lineTotal()).isEqualByComparingTo("60"));
        assertThat(draft.details().getGstAmount()).isEqualByComparingTo("5");
        assertThat(draft.details().getQstAmount()).isEqualByComparingTo("9.98");
        assertThat(draft.details().getTotalAmount()).isEqualByComparingTo("114.98");
        assertThatThrownBy(() -> service.send(501, "other").block()).isInstanceOf(ResponseStatusException.class);

        when(email.send(any())).thenReturn(Mono.error(new IllegalStateException("offline")));
        var sent = service.send(501, "assigned").block();
        assertThat(sent.details().getStatus()).isEqualTo("SENT");
        var sentAt = quotes.findById(501).block().getSentAt();
        assertThat(sentAt).isNotNull();
        assertThat(sent.expiresAt()).isEqualTo(sentAt.plus(Duration.ofDays(30)));
        assertThat(sent.emailFailed()).isTrue();
        assertThat(service.review(501, "assigned").block().details()).isEqualTo(sent.details());
        assertThat(sent.alreadySent()).isFalse();
        var duplicate = service.send(501, "assigned").block();
        assertThat(duplicate.alreadySent()).isTrue();
        assertThat(duplicate.details()).isEqualTo(sent.details());
        assertThat(duplicate.lines()).isEqualTo(sent.lines());
        assertThat(duplicate.expiresAt()).isEqualTo(sent.expiresAt());
        assertThat(quotes.findById(501).block().getSentAt()).isEqualTo(sentAt);
        var mail = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email).send(mail.capture());
        assertThat(mail.getValue().to()).isEqualTo("client@example.org");
        assertThat(mail.getValue().text()).contains("114,98", "$", "/track/").doesNotContain(sent.expiresAt().toString());
        assertThat(db.sql("SELECT status FROM quote_requests WHERE id = 501")
                .map(row -> row.get("status", String.class)).one().block()).isEqualTo("QUOTED");
        assertThat(db.sql("SELECT COUNT(*) FROM tracking_links WHERE quote_request_id = 'request501'")
                .map(row -> row.get(0, Long.class)).one().block()).isEqualTo(1L);
    }
}
