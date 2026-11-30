package com.prosperr.voucherstore.webhook;

import com.prosperr.voucherstore.order.MaskedVoucher;
import com.prosperr.voucherstore.order.OrderStatus;
import com.prosperr.voucherstore.order.OrderUpdate;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Turns a raw transaction-status webhook body into an {@link OrderUpdate}. */
@Component
public class TransactionWebhookParser {
    private final ObjectMapper objectMapper;

    public TransactionWebhookParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public OrderUpdate parse(byte[] rawBody) {
        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Webhook body is not valid JSON");
        }
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("Webhook body must be a JSON object");
        }

        String transactionReferenceId = text(root, "transactionReferenceId");
        if (transactionReferenceId == null || transactionReferenceId.isBlank()) {
            throw new IllegalArgumentException("transactionReferenceId is missing");
        }
        OrderStatus status = OrderStatus.parse(text(root, "orderStatus"));

        List<MaskedVoucher> vouchers = new ArrayList<>();
        JsonNode voucherArray = root.path("vouchers");
        if (voucherArray.isArray()) {
            for (JsonNode voucher : voucherArray) {
                vouchers.add(new MaskedVoucher(
                        text(voucher, "id"),
                        text(voucher, "brandId"),
                        text(voucher, "brandName"),
                        text(voucher, "cardType"),
                        MaskedVoucher.mask(text(voucher, "cardNumber")),
                        text(voucher, "validTill"),
                        decimal(voucher, "amount")));
            }
        }

        return new OrderUpdate(
                transactionReferenceId.trim(),
                text(root, "userId"),
                text(root, "brandName"),
                decimal(root, "amount"),
                decimal(root, "discountAmount"),
                status,
                vouchers.size(),
                objectMapper.writeValueAsString(vouchers),
                new String(rawBody, StandardCharsets.UTF_8),
                text(root, "timestamp"));
    }

    static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) {
            return null;
        }
        return value.isValueNode() ? value.asString() : value.toString();
    }

    static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) {
            return null;
        }
        if (value.isNumber()) {
            return value.decimalValue();
        }
        try {
            return new BigDecimal(value.asString().trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
