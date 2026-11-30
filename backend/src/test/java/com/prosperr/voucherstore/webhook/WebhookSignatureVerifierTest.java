package com.prosperr.voucherstore.webhook;

import static org.assertj.core.api.Assertions.assertThat;

import com.prosperr.voucherstore.config.HubbleProperties;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WebhookSignatureVerifierTest {
    private static HubbleProperties withSecret(String secret) {
        return new HubbleProperties("staging", null, null, "c", "a", secret, null, null, null, null, null, null);
    }

    @Test
    void matchesKnownHmacSha256Base64() {
        // echo -n '{"a":1}' | openssl dgst -sha256 -hmac secret -binary | base64
        byte[] body = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);
        String expected = "qp4uNXX11wmLbKzNeQiIw21f22M0KnO62i1qUXR6hJQ=";
        assertThat(WebhookSignatureVerifier.sign(body, "secret")).isEqualTo(expected);
        assertThat(new WebhookSignatureVerifier(withSecret("secret")).isValid(body, expected)).isTrue();
    }

    @Test
    void rejectsWrongMissingOrUnconfiguredSignatures() {
        byte[] body = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);
        WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(withSecret("secret"));
        assertThat(verifier.isValid(body, WebhookSignatureVerifier.sign(body, "other"))).isFalse();
        assertThat(verifier.isValid(body, null)).isFalse();
        assertThat(verifier.isValid("{\"a\": 1}".getBytes(StandardCharsets.UTF_8),
                WebhookSignatureVerifier.sign(body, "secret"))).isFalse();
        assertThat(new WebhookSignatureVerifier(withSecret("")).isValid(body, WebhookSignatureVerifier.sign(body, "secret"))).isFalse();
    }
}
