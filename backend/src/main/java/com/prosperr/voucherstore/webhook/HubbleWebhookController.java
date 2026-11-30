package com.prosperr.voucherstore.webhook;

import com.prosperr.voucherstore.order.OrderUpdate;
import com.prosperr.voucherstore.order.VoucherOrderService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Public webhook endpoints registered in the Hubble integration portal.
 * Every request must carry a valid X-Verify signature over the raw body, otherwise 401.
 */
@RestController
@RequestMapping("/api/webhooks/hubble")
public class HubbleWebhookController {
    static final String SIGNATURE_HEADER = "X-Verify";
    private static final Logger log = LoggerFactory.getLogger(HubbleWebhookController.class);

    private final WebhookSignatureVerifier verifier;
    private final TransactionWebhookParser parser;
    private final VoucherOrderService orderService;
    private final CatalogEventRepository catalogEvents;
    private final ObjectMapper objectMapper;

    public HubbleWebhookController(WebhookSignatureVerifier verifier, TransactionWebhookParser parser,
            VoucherOrderService orderService, CatalogEventRepository catalogEvents, ObjectMapper objectMapper) {
        this.verifier = verifier;
        this.parser = parser;
        this.orderService = orderService;
        this.catalogEvents = catalogEvents;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/transaction-status")
    public ResponseEntity<Map<String, Object>> transactionStatus(
            @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody(required = false) byte[] rawBody) {
        ResponseEntity<Map<String, Object>> rejected = rejectIfUnsigned("transaction-status", signature, rawBody);
        if (rejected != null) {
            return rejected;
        }
        OrderUpdate update;
        try {
            update = parser.parse(rawBody);
        } catch (IllegalArgumentException exception) {
            log.warn("Rejected transaction-status webhook: {}", exception.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
        }
        VoucherOrderService.Outcome outcome = applyWithRetry(update);
        return ResponseEntity.ok(Map.of("received", true, "outcome", outcome.name()));
    }

    @PostMapping("/brand-updated")
    public ResponseEntity<Map<String, Object>> brandUpdated(
            @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody(required = false) byte[] rawBody) {
        return storeCatalogEvent("brand-updated", signature, rawBody);
    }

    @PostMapping("/partner-discount")
    public ResponseEntity<Map<String, Object>> partnerDiscount(
            @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody(required = false) byte[] rawBody) {
        return storeCatalogEvent("partner-discount", signature, rawBody);
    }

    /** Recent brand and discount events, for checking what Hubble has sent. */
    @GetMapping("/catalog-events")
    public List<Map<String, Object>> recentCatalogEvents() {
        return catalogEvents.findTop50ByOrderByReceivedAtDesc().stream()
                .map(event -> Map.<String, Object>of(
                        "id", event.getId(),
                        "source", event.getSource(),
                        "eventType", event.getEventType() == null ? "" : event.getEventType(),
                        "receivedAt", event.getReceivedAt(),
                        "payload", event.getPayload()))
                .toList();
    }

    private ResponseEntity<Map<String, Object>> storeCatalogEvent(String source, String signature, byte[] rawBody) {
        ResponseEntity<Map<String, Object>> rejected = rejectIfUnsigned(source, signature, rawBody);
        if (rejected != null) {
            return rejected;
        }
        String eventType;
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            eventType = root == null ? null : TransactionWebhookParser.text(root, "event");
        } catch (JacksonException exception) {
            return ResponseEntity.badRequest().body(Map.of("error", "Webhook body is not valid JSON"));
        }
        catalogEvents.save(new CatalogEvent(source, eventType, new String(rawBody, StandardCharsets.UTF_8), Instant.now()));
        log.info("Stored {} webhook event {}", source, eventType);
        return ResponseEntity.ok(Map.of("received", true));
    }

    private ResponseEntity<Map<String, Object>> rejectIfUnsigned(String source, String signature, byte[] rawBody) {
        if (!verifier.isConfigured()) {
            log.error("{} webhook rejected: HUBBLE_WEBHOOK_SECRET is not configured", source);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "Webhook secret not configured"));
        }
        if (rawBody == null || rawBody.length == 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "Empty body"));
        }
        if (!verifier.isValid(rawBody, signature)) {
            log.warn("{} webhook rejected: invalid or missing {} signature", source, SIGNATURE_HEADER);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid signature"));
        }
        return null;
    }

    /** Two deliveries of the same order racing each other: the loser retries once and sees the stored row. */
    private VoucherOrderService.Outcome applyWithRetry(OrderUpdate update) {
        try {
            return orderService.apply(update);
        } catch (DataIntegrityViolationException | OptimisticLockingFailureException exception) {
            log.info("Concurrent delivery for order {}, retrying", update.transactionReferenceId());
            return orderService.apply(update);
        }
    }
}
