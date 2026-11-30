package com.prosperr.voucherstore.analytics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, Long> {
    long countByEventName(String eventName);

    List<AnalyticsEvent> findTop50ByOrderByReceivedAtDesc();
}
