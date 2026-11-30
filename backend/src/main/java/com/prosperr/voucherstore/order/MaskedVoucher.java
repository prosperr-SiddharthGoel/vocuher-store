package com.prosperr.voucherstore.order;

import java.math.BigDecimal;

/** Voucher details safe to show in our own history screen: card number masked, PIN never stored here. */
public record MaskedVoucher(
        String id,
        String brandId,
        String brandName,
        String cardType,
        String cardNumberMasked,
        String validTill,
        BigDecimal amount) {

    public static String mask(String cardNumber) {
        if (cardNumber == null || cardNumber.isBlank()) {
            return null;
        }
        String trimmed = cardNumber.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "****" + trimmed.substring(trimmed.length() - 4);
    }
}
