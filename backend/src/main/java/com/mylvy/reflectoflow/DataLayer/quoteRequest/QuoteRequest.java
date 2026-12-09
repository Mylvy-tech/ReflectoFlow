package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Table(name = "quote_requests")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class QuoteRequest {
    @Id
    private Integer id;

    @Embedded.Nullable
    private QuoteRequestIdentifier quoteRequestIdentifier;

    @Column("name")
    private String name;

    @Column("email")
    private String email;

    @Column("phone")
    private String phone;

    @Embedded.Nullable
    private SiteAddress serviceAddress;

    @Column("status")
    private QuoteRequestStatus status;

    @Column("main_objective")
    private QuoteRequestObjective mainObjective;

    @Column("project_type")
    private RequestedProjectType requestedProjectType;


    @Column("desired_film")
    private String desiredFilm;

    @Column("requested_window_count")
    private Integer requestedWindowCount;

    // 1 to 5, only when the Visitor gave one
    @Column("privacy_importance")
    private Integer privacyImportance;

    @Column("project_description")
    private String projectDescription;

    @Column("requested_at")
    private Instant requestedAt;

    // "fr" or "en": the language the Visitor used. Emails to the Visitor use it.
    @Column("language")
    private String language;



}
