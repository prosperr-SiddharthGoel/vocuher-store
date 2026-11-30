package com.prosperr.voucherstore.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

/** Voucher history recorded from webhooks. Raw payloads (with full codes and PINs) are never returned. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    public record OrderResponse(
            String transactionReferenceId,
            String employeeId,
            String brandName,
            BigDecimal amount,
            BigDecimal discountAmount,
            OrderStatus status,
            int voucherCount,
            List<MaskedVoucher> vouchers,
            int webhookDeliveries,
            Instant createdAt,
            Instant updatedAt) {
    }

    private final VoucherOrderRepository repository;
    private final ObjectMapper objectMapper;

    public OrderController(VoucherOrderRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public List<OrderResponse> list(@RequestParam(required = false) String employeeId) {
        List<VoucherOrder> orders = (employeeId == null || employeeId.isBlank())
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByUserIdOrderByCreatedAtDesc(employeeId);
        return orders.stream().map(this::toResponse).toList();
    }

    @GetMapping("/{transactionReferenceId}")
    public OrderResponse get(@PathVariable String transactionReferenceId) {
        return repository.findByTransactionReferenceId(transactionReferenceId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private OrderResponse toResponse(VoucherOrder order) {
        List<MaskedVoucher> vouchers = order.getMaskedVouchersJson() == null
                ? List.of()
                : List.of(objectMapper.readValue(order.getMaskedVouchersJson(), MaskedVoucher[].class));
        return new OrderResponse(
                order.getTransactionReferenceId(),
                order.getUserId(),
                order.getBrandName(),
                order.getAmount(),
                order.getDiscountAmount(),
                order.getStatus(),
                order.getVoucherCount(),
                vouchers,
                order.getWebhookDeliveries(),
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}
