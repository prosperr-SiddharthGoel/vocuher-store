package com.prosperr.voucherstore.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

/** One Hubble order, keyed by transactionReferenceId and kept up to date from transaction-status webhooks. */
@Entity
@Table(name = "voucher_orders",
        uniqueConstraints = @UniqueConstraint(name = "uk_order_txn_ref", columnNames = "transaction_reference_id"),
        indexes = @Index(name = "ix_order_user", columnList = "user_id"))
public class VoucherOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "transaction_reference_id", nullable = false, length = 128)
    private String transactionReferenceId;

    @Column(name = "user_id", length = 128)
    private String userId;

    private String brandName;

    @Column(precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(precision = 14, scale = 2)
    private BigDecimal discountAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OrderStatus status;

    private int voucherCount;

    /** JSON array of vouchers with card numbers masked and PINs removed; safe to return to the app. */
    @Lob
    @Column(columnDefinition = "CLOB")
    private String maskedVouchersJson;

    /** Exact webhook body last applied (contains full voucher codes; never exposed by the API). */
    @Lob
    @Column(columnDefinition = "CLOB")
    private String rawPayload;

    private String hubbleTimestamp;

    private int webhookDeliveries;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected VoucherOrder() {
    }

    public VoucherOrder(String transactionReferenceId, Instant now) {
        this.transactionReferenceId = transactionReferenceId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void apply(OrderUpdate update, Instant now) {
        this.userId = update.userId();
        this.brandName = update.brandName();
        this.amount = update.amount();
        this.discountAmount = update.discountAmount();
        this.status = update.status();
        this.voucherCount = update.voucherCount();
        this.maskedVouchersJson = update.maskedVouchersJson();
        this.rawPayload = update.rawPayload();
        this.hubbleTimestamp = update.hubbleTimestamp();
        this.updatedAt = now;
    }

    public void recordDelivery() {
        this.webhookDeliveries++;
    }

    public Long getId() {
        return id;
    }

    public String getTransactionReferenceId() {
        return transactionReferenceId;
    }

    public String getUserId() {
        return userId;
    }

    public String getBrandName() {
        return brandName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public int getVoucherCount() {
        return voucherCount;
    }

    public String getMaskedVouchersJson() {
        return maskedVouchersJson;
    }

    public String getRawPayload() {
        return rawPayload;
    }

    public String getHubbleTimestamp() {
        return hubbleTimestamp;
    }

    public int getWebhookDeliveries() {
        return webhookDeliveries;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
