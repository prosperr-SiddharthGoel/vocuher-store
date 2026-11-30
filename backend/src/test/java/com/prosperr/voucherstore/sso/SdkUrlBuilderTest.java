package com.prosperr.voucherstore.sso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.prosperr.voucherstore.config.HubbleProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SdkUrlBuilderTest {
    private final SdkUrlBuilder builder = new SdkUrlBuilder(new HubbleProperties(
            "staging", "https://sdk.dev.myhubble.money/", null, "client 1", "s+cret&=", "w", null, null, null, null, null, null));

    @Test
    void buildsHomeUrlWithEncodedCredentials() {
        String url = builder.build(null, null, "aaa.bbb.ccc");
        assertThat(url).isEqualTo("https://sdk.dev.myhubble.money/?clientId=client%201&appSecret=s%2Bcret%26%3D"
                + "&token=aaa.bbb.ccc&wrap-plt=rn");
    }

    @Test
    void buildsDeepLinksWithAllowedParams() {
        assertThat(builder.build("/search", Map.of("category", "FOOD"), "t"))
                .startsWith("https://sdk.dev.myhubble.money/search?").endsWith("&category=FOOD");

        Map<String, String> params = new LinkedHashMap<>();
        params.put("amount", "500");
        params.put("exitOnBack", "true");
        assertThat(builder.build("/buy/01GMAVS2CHXR0XP1BZSTA9A44K", params, "t"))
                .startsWith("https://sdk.dev.myhubble.money/buy/01GMAVS2CHXR0XP1BZSTA9A44K?")
                .endsWith("&amount=500&exitOnBack=true");

        assertThat(builder.build("/transactions", Map.of("showBackButton", "true"), "t"))
                .contains("/transactions?");
    }

    @Test
    void webPlatformOmitsWrapPlatform() {
        assertThat(builder.build("/", null, "t", "web"))
                .isEqualTo("https://sdk.dev.myhubble.money/?clientId=client%201&appSecret=s%2Bcret%26%3D&token=t");
        assertThat(builder.build("/", null, "t", "rn")).endsWith("&wrap-plt=rn");
        assertThatThrownBy(() -> builder.build("/", null, "t", "flutter")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsUnknownRoutesAndParams() {
        assertThatThrownBy(() -> builder.build("https://evil.example", null, "t")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.build("/buy/../admin", null, "t")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.build("/search", Map.of("token", "x"), "t")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.build("/help", Map.of("amount", "1"), "t")).isInstanceOf(IllegalArgumentException.class);
    }
}
