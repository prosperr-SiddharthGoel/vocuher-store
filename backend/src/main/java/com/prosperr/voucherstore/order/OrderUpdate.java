package com.prosperr.voucherstore.order;

import java.math.BigDecimal;

/** The parsed content of one transaction-status webhook. */
public record OrderUpdate(
        String transactionReferenceId,
        String userId,
        String brandName,
        BigDecimal amount,
        BigDecimal discountAmount,
        OrderStatus status,
        int voucherCount,
        String maskedVouchersJson,
        String rawPayload,
        String hubbleTimestamp) {
}
