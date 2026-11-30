package com.prosperr.voucherstore;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.prosperr.voucherstore.order.VoucherOrderRepository;
import com.prosperr.voucherstore.webhook.WebhookSignatureVerifier;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiIntegrationTest {
    private static final String WEBHOOK_SECRET = "test-webhook-secret";
    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final Path KEY_FILE = writeKey();

    @LocalServerPort
    int port;

    @Autowired
    VoucherOrderRepository orders;

    private final HttpClient http = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.config.import", () -> "");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:voucherstore-test;DB_CLOSE_DELAY=-1");
        registry.add("hubble.client-id", () -> "test-client");
        registry.add("hubble.app-secret", () -> "test-app-secret");
        registry.add("hubble.webhook-secret", () -> WEBHOOK_SECRET);
        registry.add("hubble.partner-secret", () -> "");
        registry.add("hubble.jwt-private-key-path", KEY_FILE::toString);
    }

    @Test
    void listsSeededEmployees() throws Exception {
        HttpResponse<String> response = get("/api/employees");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("emp-001").doesNotContain("phoneNumber");
    }

    @Test
    void sessionReturnsSdkUrlWithFreshSignedToken() throws Exception {
        HttpResponse<String> response = post("/api/sdk/session",
                "{\"employeeId\":\"emp-002\",\"route\":\"/search\",\"params\":{\"category\":\"FOOD\"}}", null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).hasValue("no-store");

        Matcher url = Pattern.compile("\"url\":\"([^\"]+)\"").matcher(response.body());
        assertThat(url.find()).isTrue();
        String sdkUrl = url.group(1);
        assertThat(sdkUrl).startsWith("https://sdk.dev.myhubble.money/search?clientId=test-client&appSecret=test-app-secret&token=")
                .contains("&wrap-plt=rn").endsWith("&category=FOOD");

        Matcher token = Pattern.compile("token=([^&]+)").matcher(sdkUrl);
        assertThat(token.find()).isTrue();
        SignedJWT jwt = SignedJWT.parse(URLDecoder.decode(token.group(1), StandardCharsets.UTF_8));
        assertThat(jwt.verify(new RSASSAVerifier((RSAPublicKey) KEY_PAIR.getPublic()))).isTrue();
        assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo("emp-002");
        assertThat(jwt.getJWTClaimsSet().getIssuer()).isEqualTo("test-client");
        assertThat(jwt.getJWTClaimsSet().getStringClaim("phoneNumber")).isEqualTo("9000000002");
    }

    @Test
    void sessionRejectsUnknownEmployeeAndRoute() throws Exception {
        assertThat(post("/api/sdk/session", "{\"employeeId\":\"nobody\"}", null).statusCode()).isEqualTo(404);
        assertThat(post("/api/sdk/session", "{\"employeeId\":\"emp-001\",\"route\":\"/admin\"}", null).statusCode()).isEqualTo(400);
        assertThat(post("/api/sdk/session", "{}", null).statusCode()).isEqualTo(400);
    }

    @Test
    void transactionWebhookIsVerifiedIdempotentAndReversible() throws Exception {
        String completed = transactionBody("TXN-1001", "COMPLETED",
                "[{\"id\":\"v1\",\"brandId\":\"b1\",\"brandName\":\"Flipkart\",\"cardType\":\"CARD_NO_AND_PIN\","
                        + "\"cardNumber\":\"1234567812345678\",\"cardPin\":\"999111\",\"validTill\":\"2027-11-29\","
                        + "\"amount\":500,\"shareImageUrl\":null,\"brandRetailModes\":null}]");

        assertThat(post("/api/webhooks/hubble/transaction-status", completed, "bad-signature").statusCode()).isEqualTo(401);
        assertThat(post("/api/webhooks/hubble/transaction-status", completed, null).statusCode()).isEqualTo(401);
        assertThat(orders.findByTransactionReferenceId("TXN-1001")).isEmpty();

        HttpResponse<String> first = signedPost("/api/webhooks/hubble/transaction-status", completed);
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(first.body()).contains("CREATED");

        HttpResponse<String> duplicate = signedPost("/api/webhooks/hubble/transaction-status", completed);
        assertThat(duplicate.statusCode()).isEqualTo(200);
        assertThat(duplicate.body()).contains("DUPLICATE");

        HttpResponse<String> lateFailure = signedPost("/api/webhooks/hubble/transaction-status",
                transactionBody("TXN-1001", "FAILED", "[]"));
        assertThat(lateFailure.body()).contains("IGNORED");

        HttpResponse<String> history = get("/api/orders?employeeId=emp-001");
        assertThat(history.body()).contains("TXN-1001").contains("COMPLETED").contains("****5678")
                .doesNotContain("1234567812345678").doesNotContain("999111");

        HttpResponse<String> reversed = signedPost("/api/webhooks/hubble/transaction-status",
                transactionBody("TXN-1001", "REVERSED", "[]"));
        assertThat(reversed.body()).contains("UPDATED");
        assertThat(get("/api/orders/TXN-1001").body()).contains("REVERSED").contains("\"webhookDeliveries\":4");

        assertThat(orders.findAll().stream().filter(o -> o.getTransactionReferenceId().equals("TXN-1001")).count())
                .isEqualTo(1);
    }

    @Test
    void transactionWebhookRejectsMalformedPayloads() throws Exception {
        assertThat(signedPost("/api/webhooks/hubble/transaction-status", "not json").statusCode()).isEqualTo(400);
        assertThat(signedPost("/api/webhooks/hubble/transaction-status", "{\"orderStatus\":\"COMPLETED\"}").statusCode())
                .isEqualTo(400);
        assertThat(signedPost("/api/webhooks/hubble/transaction-status",
                "{\"transactionReferenceId\":\"X\",\"orderStatus\":\"WHATEVER\"}").statusCode()).isEqualTo(400);
    }

    @Test
    void catalogWebhooksAreStored() throws Exception {
        String body = "{\"event\":\"PARTNER_DISCOUNT_UPDATED\",\"details\":{\"brandId\":\"b1\",\"subventionPercentage\":2}}";
        assertThat(signedPost("/api/webhooks/hubble/partner-discount", body).statusCode()).isEqualTo(200);
        assertThat(signedPost("/api/webhooks/hubble/brand-updated", "{\"event\":\"BRAND_DISABLED\",\"details\":{}}")
                .statusCode()).isEqualTo(200);
        assertThat(post("/api/webhooks/hubble/brand-updated", body, "nope").statusCode()).isEqualTo(401);
        assertThat(get("/api/webhooks/hubble/catalog-events").body())
                .contains("PARTNER_DISCOUNT_UPDATED").contains("BRAND_DISABLED");
    }

    @Test
    void analyticsEventsFeedPaymentSuccessRate() throws Exception {
        assertThat(post("/api/events", "{\"employeeId\":\"emp-003\",\"event\":\"payment_initiated\",\"properties\":{\"amount\":100}}", null)
                .statusCode()).isEqualTo(202);
        post("/api/events", "{\"employeeId\":\"emp-003\",\"event\":\"payment_success\",\"properties\":{\"amount\":100}}", null);
        assertThat(post("/api/events", "{\"properties\":{}}", null).statusCode()).isEqualTo(400);

        String summary = get("/api/events/summary").body();
        assertThat(summary).contains("\"payment_initiated\":1").contains("\"payment_success\":1")
                .contains("\"paymentSuccessRate\":1.0").contains("\"alert\":false");
    }

    private static String transactionBody(String reference, String status, String vouchers) {
        return "{\"transactionReferenceId\":\"" + reference + "\",\"partnerCoinTransactionId\":null,"
                + "\"partnerCoinReversalTransactionId\":null,\"partnerCoinsDebited\":0,\"amount\":500,"
                + "\"discountAmount\":6.25,\"timestamp\":\"2026-11-29T10:00:00Z\",\"userId\":\"emp-001\","
                + "\"vouchers\":" + vouchers + ",\"brandName\":\"Flipkart\",\"orderStatus\":\"" + status + "\"}";
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> signedPost(String path, String body) throws IOException, InterruptedException {
        return post(path, body, WebhookSignatureVerifier.sign(body.getBytes(StandardCharsets.UTF_8), WEBHOOK_SECRET));
    }

    private HttpResponse<String> post(String path, String body, String signature) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (signature != null) {
            request.header("X-Verify", signature);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Path writeKey() {
        try {
            Path file = Files.createTempFile("hubble-test-key", ".pem");
            file.toFile().deleteOnExit();
            Files.writeString(file, "-----BEGIN PRIVATE KEY-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(KEY_PAIR.getPrivate().getEncoded())
                    + "\n-----END PRIVATE KEY-----\n");
            return file;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
