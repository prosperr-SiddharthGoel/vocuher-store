package com.prosperr.voucherstore.webhook;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/** Brand and partner-discount webhook events (NEW_BRAND_CREATED, BRAND_DISABLED, PARTNER_DISCOUNT_UPDATED, ...). */
@Entity
@Table(name = "catalog_events")
public class CatalogEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(length = 64)
    private String eventType;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String payload;

    @Column(nullable = false)
    private Instant receivedAt;

    protected CatalogEvent() {
    }

    public CatalogEvent(String source, String eventType, String payload, Instant receivedAt) {
        this.source = source;
        this.eventType = eventType;
        this.payload = payload;
        this.receivedAt = receivedAt;
    }

    public Long getId() {
        return id;
    }

    public String getSource() {
        return source;
    }

    public String getEventType() {
        return eventType;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
