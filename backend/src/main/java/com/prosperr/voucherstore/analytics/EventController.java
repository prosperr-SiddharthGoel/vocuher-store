package com.prosperr.voucherstore.analytics;

import com.prosperr.voucherstore.config.HubbleProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

/**
 * Receives SDK analytics events from the app and reports the payment success rate
 * (payment_success / payment_initiated) with a simple threshold alert.
 */
@RestController
@RequestMapping("/api/events")
public class EventController {
    public record EventRequest(String employeeId, @NotBlank @Size(max = 96) String event, Map<String, Object> properties) {
    }

    private static final Logger log = LoggerFactory.getLogger(EventController.class);
    private static final List<String> TRACKED = List.of(
            "payment_initiated", "payment_success", "payment_fail",
            "voucher_generation_success", "voucher_generation_fail");

    private final AnalyticsEventRepository repository;
    private final ObjectMapper objectMapper;
    private final HubbleProperties properties;

    public EventController(AnalyticsEventRepository repository, ObjectMapper objectMapper, HubbleProperties properties) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void record(@Valid @RequestBody EventRequest request) {
        String propertiesJson = request.properties() == null ? null : objectMapper.writeValueAsString(request.properties());
        repository.save(new AnalyticsEvent(request.employeeId(), request.event(), propertiesJson, Instant.now()));
        log.info("SDK event {} employee={} properties={}", request.event(), request.employeeId(), propertiesJson);
        if ("payment_fail".equals(request.event()) || "voucher_generation_fail".equals(request.event())) {
            Map<String, Object> current = summary();
            if (Boolean.TRUE.equals(current.get("alert"))) {
                log.warn("ALERT payment success rate {} is below {}", current.get("paymentSuccessRate"),
                        properties.minPaymentSuccessRate());
            }
        }
    }

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        Map<String, Object> counts = new LinkedHashMap<>();
        for (String name : TRACKED) {
            counts.put(name, repository.countByEventName(name));
        }
        long initiated = (long) counts.get("payment_initiated");
        long success = (long) counts.get("payment_success");
        Double rate = initiated == 0 ? null : Math.min(1.0, (double) success / initiated);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("counts", counts);
        result.put("paymentSuccessRate", rate);
        result.put("threshold", properties.minPaymentSuccessRate());
        result.put("alert", rate != null && initiated >= properties.minAlertSampleSize()
                && rate < properties.minPaymentSuccessRate());
        return result;
    }

    @GetMapping("/recent")
    public List<Map<String, Object>> recent() {
        return repository.findTop50ByOrderByReceivedAtDesc().stream()
                .map(event -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("event", event.getEventName());
                    row.put("employeeId", event.getEmployeeId());
                    row.put("properties", event.getPropertiesJson());
                    row.put("receivedAt", event.getReceivedAt());
                    return row;
                })
                .toList();
    }
}
