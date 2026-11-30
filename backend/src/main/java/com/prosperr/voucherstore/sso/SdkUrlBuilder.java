package com.prosperr.voucherstore.sso;

import com.prosperr.voucherstore.config.HubbleProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Builds the Hubble SDK URL: {sdkBaseUrl}{route}?clientId=..&appSecret=..&token=..&wrap-plt=rn[&route params].
 * Only documented deep-link routes and their documented parameters are accepted.
 */
@Component
public class SdkUrlBuilder {
    private record RouteRule(Pattern pattern, Set<String> allowedParams) {
    }

    private static final Set<String> NAVIGATION_PARAMS = Set.of("showBackButton", "exitOnBack");

    private static final List<RouteRule> ROUTES = List.of(
            new RouteRule(Pattern.compile("/"), Set.of()),
            new RouteRule(Pattern.compile("/search"), Set.of("category")),
            new RouteRule(Pattern.compile("/buy/[A-Za-z0-9]+"),
                    Set.of("amount", "denominations", "coupon", "skipToPayment", "showBackButton", "exitOnBack")),
            new RouteRule(Pattern.compile("/transactions"), NAVIGATION_PARAMS),
            new RouteRule(Pattern.compile("/transaction/[A-Za-z0-9_-]+"), NAVIGATION_PARAMS),
            new RouteRule(Pattern.compile("/help"), Set.of()));

    private final HubbleProperties properties;

    public SdkUrlBuilder(HubbleProperties properties) {
        this.properties = properties;
    }

    /** Host platforms: "rn" (React Native WebView, the default) adds wrap-plt; "web" (browser iframe) omits it. */
    public static final Set<String> PLATFORMS = Set.of("rn", "web");

    public String build(String route, Map<String, String> routeParams, String token) {
        return build(route, routeParams, token, null);
    }

    public String build(String route, Map<String, String> routeParams, String token, String platform) {
        String host = (platform == null || platform.isBlank()) ? "rn" : platform.trim().toLowerCase();
        if (!PLATFORMS.contains(host)) {
            throw new IllegalArgumentException("Unsupported platform: " + platform);
        }
        String normalizedRoute = (route == null || route.isBlank()) ? "/" : route.trim();
        RouteRule rule = ROUTES.stream()
                .filter(candidate -> candidate.pattern().matcher(normalizedRoute).matches())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported SDK route: " + normalizedRoute));

        if (HubbleProperties.isBlank(properties.clientId()) || HubbleProperties.isBlank(properties.appSecret())) {
            throw new IllegalStateException("HUBBLE_CLIENT_ID and HUBBLE_APP_SECRET must be set to open the SDK.");
        }

        Map<String, String> query = new LinkedHashMap<>();
        query.put("clientId", properties.clientId());
        query.put("appSecret", properties.appSecret());
        query.put("token", token);
        if (!"web".equals(host)) {
            query.put("wrap-plt", properties.wrapPlatform());
        }
        if (routeParams != null) {
            routeParams.forEach((key, value) -> {
                if (!rule.allowedParams().contains(key)) {
                    throw new IllegalArgumentException("Parameter '" + key + "' is not allowed for route " + normalizedRoute);
                }
                if (value != null && !value.isBlank()) {
                    query.put(key, value.trim());
                }
            });
        }

        StringJoiner joiner = new StringJoiner("&");
        query.forEach((key, value) -> joiner.add(encode(key) + "=" + encode(value)));
        return properties.sdkBaseUrl() + normalizedRoute + "?" + joiner;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
