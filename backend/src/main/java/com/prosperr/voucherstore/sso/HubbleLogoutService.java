package com.prosperr.voucherstore.sso;

import com.prosperr.voucherstore.config.HubbleProperties;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls Hubble's partner logout API so the user's 24h SDK session ends when they log out or switch accounts.
 * Optional: skipped when HUBBLE_PARTNER_SECRET is not configured.
 */
@Service
public class HubbleLogoutService {
    private static final Logger log = LoggerFactory.getLogger(HubbleLogoutService.class);

    private final HubbleProperties properties;
    private final RestClient restClient;

    public HubbleLogoutService(HubbleProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder().baseUrl(properties.apiBaseUrl()).build();
    }

    public Map<String, Object> logout(String userId) {
        if (HubbleProperties.isBlank(properties.partnerSecret())) {
            return Map.of("loggedOut", false, "reason", "HUBBLE_PARTNER_SECRET not configured; skipped");
        }
        try {
            restClient.post()
                    .uri("/v1/auth/partner/logout-user")
                    .header("X-PARTNER-SECRET", properties.partnerSecret())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("userId", userId))
                    .retrieve()
                    .toBodilessEntity();
            return Map.of("loggedOut", true);
        } catch (RestClientException exception) {
            log.warn("Hubble logout failed for user {}: {}", userId, exception.getMessage());
            return Map.of("loggedOut", false, "reason", "Hubble logout call failed");
        }
    }
}
