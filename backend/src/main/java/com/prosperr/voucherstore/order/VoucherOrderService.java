package com.prosperr.voucherstore.order;

import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies transaction-status webhooks idempotently, keyed by transactionReferenceId.
 * Rules: redelivery of the same status is a no-op; REVERSED is terminal and overrides anything;
 * a COMPLETED order is never downgraded to FAILED by a late or out-of-order delivery.
 */
@Service
public class VoucherOrderService {
    public enum Outcome { CREATED, UPDATED, DUPLICATE, IGNORED }

    private static final Logger log = LoggerFactory.getLogger(VoucherOrderService.class);

    private final VoucherOrderRepository repository;
    private final Clock clock;

    @Autowired
    public VoucherOrderService(VoucherOrderRepository repository) {
        this(repository, Clock.systemUTC());
    }

    VoucherOrderService(VoucherOrderRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Outcome apply(OrderUpdate update) {
        Optional<VoucherOrder> existing = repository.findByTransactionReferenceId(update.transactionReferenceId());
        if (existing.isEmpty()) {
            VoucherOrder order = new VoucherOrder(update.transactionReferenceId(), clock.instant());
            order.apply(update, clock.instant());
            order.recordDelivery();
            repository.saveAndFlush(order);
            log.info("Order {} created with status {}", update.transactionReferenceId(), update.status());
            return Outcome.CREATED;
        }

        VoucherOrder order = existing.get();
        order.recordDelivery();
        OrderStatus current = order.getStatus();
        OrderStatus incoming = update.status();

        if (current == incoming) {
            log.info("Order {} duplicate {} delivery ignored", update.transactionReferenceId(), incoming);
            return Outcome.DUPLICATE;
        }
        if (current == OrderStatus.REVERSED
                || (current == OrderStatus.COMPLETED && incoming == OrderStatus.FAILED)) {
            log.warn("Order {} transition {} -> {} ignored", update.transactionReferenceId(), current, incoming);
            return Outcome.IGNORED;
        }
        order.apply(update, clock.instant());
        log.info("Order {} updated {} -> {}", update.transactionReferenceId(), current, incoming);
        return Outcome.UPDATED;
    }
}
