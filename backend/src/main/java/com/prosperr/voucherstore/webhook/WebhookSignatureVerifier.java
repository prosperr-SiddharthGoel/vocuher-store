package com.prosperr.voucherstore.webhook;

import com.prosperr.voucherstore.config.HubbleProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Verifies Hubble's X-Verify header: Base64(HMAC-SHA256(rawBody, signatureSecret)).
 * The signature is computed over the exact bytes received, never over re-serialized JSON.
 */
@Component
public class WebhookSignatureVerifier {
    private static final String ALGORITHM = "HmacSHA256";

    private final HubbleProperties properties;

    public WebhookSignatureVerifier(HubbleProperties properties) {
        this.properties = properties;
    }

    public boolean isConfigured() {
        return !HubbleProperties.isBlank(properties.webhookSecret());
    }

    public boolean isValid(byte[] rawBody, String signatureHeader) {
        if (!isConfigured() || signatureHeader == null || signatureHeader.isBlank() || rawBody == null) {
            return false;
        }
        byte[] expected = sign(rawBody, properties.webhookSecret()).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = signatureHeader.trim().getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual);
    }

    public static String sign(byte[] rawBody, String secret) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return Base64.getEncoder().encodeToString(mac.doFinal(rawBody));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", exception);
        }
    }
}
