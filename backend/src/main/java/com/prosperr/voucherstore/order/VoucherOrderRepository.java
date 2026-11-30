package com.prosperr.voucherstore.order;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoucherOrderRepository extends JpaRepository<VoucherOrder, Long> {
    Optional<VoucherOrder> findByTransactionReferenceId(String transactionReferenceId);

    List<VoucherOrder> findByUserIdOrderByCreatedAtDesc(String userId);

    List<VoucherOrder> findAllByOrderByCreatedAtDesc();
}
