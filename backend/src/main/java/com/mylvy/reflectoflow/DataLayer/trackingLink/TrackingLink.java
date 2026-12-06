package com.mylvy.reflectoflow.DataLayer.trackingLink;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

// A tracking link sent to a Visitor. The token itself is never stored: only its SHA-256 hash.
@Table(name = "tracking_links")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrackingLink {
    @Id
    private Integer id;

    // The public id of the quote request (quote_requests.quote_request_id)
    @Column("quote_request_id")
    private String quoteRequestId;

    @Column("token_hash")
    private String tokenHash;

    @Column("expires_at")
    private Instant expiresAt;

    @Column("created_at")
    private Instant createdAt;
}
