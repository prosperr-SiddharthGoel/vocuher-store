package com.prosperr.voucherstore.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Logs which Hubble settings are present (never their values) so misconfiguration is obvious at startup. */
@Component
public class StartupConfigCheck {
    private static final Logger log = LoggerFactory.getLogger(StartupConfigCheck.class);

    private final HubbleProperties properties;

    public StartupConfigCheck(HubbleProperties properties) {
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void report() {
        log.info("Hubble env={} sdkBaseUrl={} apiBaseUrl={}",
                properties.env(), properties.sdkBaseUrl(), properties.apiBaseUrl());
        warnIfMissing("HUBBLE_CLIENT_ID", properties.clientId());
        warnIfMissing("HUBBLE_APP_SECRET", properties.appSecret());
        warnIfMissing("HUBBLE_WEBHOOK_SECRET", properties.webhookSecret());
        if (properties.hasInlinePrivateKey()) {
            log.info("JWT private key loaded from HUBBLE_JWT_PRIVATE_KEY");
        } else if (!Files.isReadable(Path.of(properties.jwtPrivateKeyPath()))) {
            log.warn("JWT private key not found: set HUBBLE_JWT_PRIVATE_KEY, or put the file at '{}' (resolved from {}). "
                    + "SDK sessions will fail.", properties.jwtPrivateKeyPath(), Path.of("").toAbsolutePath());
        }
        boolean devSdkHost = properties.sdkBaseUrl().contains(".dev.");
        if (properties.isProduction() == devSdkHost) {
            log.warn("HUBBLE_ENV={} does not match HUBBLE_SDK_BASE_URL={}. Staging and production credentials must not be mixed.",
                    properties.env(), properties.sdkBaseUrl());
        }
    }

    private static void warnIfMissing(String name, String value) {
        if (HubbleProperties.isBlank(value)) {
            log.warn("{} is not set. Add it to backend/.env.", name);
        }
    }
}
