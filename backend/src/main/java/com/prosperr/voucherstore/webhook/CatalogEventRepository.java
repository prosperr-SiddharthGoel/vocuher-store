package com.prosperr.voucherstore.webhook;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogEventRepository extends JpaRepository<CatalogEvent, Long> {
    List<CatalogEvent> findTop50ByOrderByReceivedAtDesc();
}
