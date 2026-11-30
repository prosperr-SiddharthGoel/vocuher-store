package com.prosperr.voucherstore.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Hubble SDK settings. Values come from environment variables or backend/.env (never from source control).
 *
 * @param env                  "staging" or "production"
 * @param sdkBaseUrl           https://sdk.dev.myhubble.money (staging) or https://sdk.myhubble.money (production)
 * @param apiBaseUrl           https://api.dev.myhubble.money (staging) or https://api.myhubble.money (production)
 * @param clientId             Hubble clientId; also the JWT "iss" claim
 * @param appSecret            Hubble appSecret; passed to the SDK URL so it can load its config
 * @param webhookSecret        Signature secret used to verify the X-Verify header on webhooks
 * @param partnerSecret        Optional X-PARTNER-SECRET used for the logout-user API
 * @param jwtPrivateKey        PKCS#8 PEM private key contents (for hosts like Render); takes precedence over the path
 * @param jwtPrivateKeyPath    PKCS#8 PEM private key file whose public half is registered in the integration portal
 * @param wrapPlatform         SDK "wrap-plt" value; "rn" for React Native
 * @param minPaymentSuccessRate Alert threshold for payment_success / payment_initiated
 * @param minAlertSampleSize   Minimum payment_initiated events before the alert can fire
 */
@ConfigurationProperties(prefix = "hubble")
public record HubbleProperties(
        String env,
        String sdkBaseUrl,
        String apiBaseUrl,
        String clientId,
        String appSecret,
        String webhookSecret,
        String partnerSecret,
        String jwtPrivateKey,
        String jwtPrivateKeyPath,
        String wrapPlatform,
        Double minPaymentSuccessRate,
        Integer minAlertSampleSize) {

    public HubbleProperties {
        env = blankToDefault(env, "staging");
        sdkBaseUrl = stripTrailingSlash(blankToDefault(sdkBaseUrl, "https://sdk.dev.myhubble.money"));
        apiBaseUrl = stripTrailingSlash(blankToDefault(apiBaseUrl, "https://api.dev.myhubble.money"));
        wrapPlatform = blankToDefault(wrapPlatform, "rn");
        jwtPrivateKeyPath = blankToDefault(jwtPrivateKeyPath, "keys/private_key_pkcs8.pem");
        minPaymentSuccessRate = minPaymentSuccessRate == null ? 0.8 : minPaymentSuccessRate;
        minAlertSampleSize = minAlertSampleSize == null ? 5 : minAlertSampleSize;
    }

    public boolean hasInlinePrivateKey() {
        return !isBlank(jwtPrivateKey);
    }

    public boolean isProduction() {
        return "production".equalsIgnoreCase(env) || "prod".equalsIgnoreCase(env);
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToDefault(String value, String fallback) {
        return isBlank(value) ? fallback : value.trim();
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
