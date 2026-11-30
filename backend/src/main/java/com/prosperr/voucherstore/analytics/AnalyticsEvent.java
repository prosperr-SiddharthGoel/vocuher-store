package com.prosperr.voucherstore.analytics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

/** An SDK analytics event (payment_initiated, payment_success, ...) forwarded by the app's WebView bridge. */
@Entity
@Table(name = "analytics_events", indexes = @Index(name = "ix_event_name", columnList = "event_name"))
public class AnalyticsEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 64)
    private String employeeId;

    @Column(name = "event_name", nullable = false, length = 96)
    private String eventName;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String propertiesJson;

    @Column(nullable = false)
    private Instant receivedAt;

    protected AnalyticsEvent() {
    }

    public AnalyticsEvent(String employeeId, String eventName, String propertiesJson, Instant receivedAt) {
        this.employeeId = employeeId;
        this.eventName = eventName;
        this.propertiesJson = propertiesJson;
        this.receivedAt = receivedAt;
    }

    public Long getId() {
        return id;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public String getEventName() {
        return eventName;
    }

    public String getPropertiesJson() {
        return propertiesJson;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
