package com.prosperr.voucherstore.sso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.prosperr.voucherstore.config.HubbleProperties;
import com.prosperr.voucherstore.employee.Employee;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class JwtSignerTest {
    private static KeyPair keyPair;
    private final Employee employee = new Employee("emp-001", "Aarav Sharma", "aarav@example.com", "9000000001", "Acme");

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    static HubbleProperties properties(String clientId) {
        return new HubbleProperties("staging", null, null, clientId, "app-secret", "hook-secret", null, null, null, null, null, null);
    }

    @Test
    void signsRs256TokenWithHubbleClaims() throws Exception {
        Instant now = Instant.parse("2026-11-29T10:15:30.789Z");
        JwtSigner signer = new JwtSigner(() -> (RSAPrivateKey) keyPair.getPrivate(), properties("prosperr-client"),
                Clock.fixed(now, ZoneOffset.UTC));

        SignedJWT jwt = SignedJWT.parse(signer.sign(employee));

        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(jwt.verify(new RSASSAVerifier((RSAPublicKey) keyPair.getPublic()))).isTrue();
        JWTClaimsSet claims = jwt.getJWTClaimsSet();
        assertThat(claims.getSubject()).isEqualTo("emp-001");
        assertThat(claims.getIssuer()).isEqualTo("prosperr-client");
        assertThat(claims.getStringClaim("phoneNumber")).isEqualTo("9000000001");
        assertThat(claims.getStringClaim("name")).isEqualTo("Aarav Sharma");
        assertThat(claims.getStringClaim("email")).isEqualTo("aarav@example.com");
        assertThat(claims.getIssueTime().toInstant()).isEqualTo(Instant.parse("2026-11-29T10:15:30Z"));
        assertThat(claims.getExpirationTime().getTime() - claims.getIssueTime().getTime()).isEqualTo(60_000L);
        assertThat(claims.getJWTID()).isNotBlank();
    }

    @Test
    void everyTokenIsUnique() {
        JwtSigner signer = new JwtSigner(() -> (RSAPrivateKey) keyPair.getPrivate(), properties("c"), Clock.systemUTC());
        assertThat(signer.sign(employee)).isNotEqualTo(signer.sign(employee));
    }

    @Test
    void requiresClientId() {
        JwtSigner signer = new JwtSigner(() -> (RSAPrivateKey) keyPair.getPrivate(), properties(""), Clock.systemUTC());
        assertThatThrownBy(() -> signer.sign(employee)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void parsesPkcs8PemAndRejectsPkcs1() {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        assertThat(PemKeys.parseRsaPrivateKey(pem).getModulus())
                .isEqualTo(((RSAPrivateKey) keyPair.getPrivate()).getModulus());
        assertThatThrownBy(() -> PemKeys.parseRsaPrivateKey("-----BEGIN RSA PRIVATE KEY-----\nAAAA\n-----END RSA PRIVATE KEY-----"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pkcs8");
    }

    @Test
    void loadsInlineKeyFromEnvironmentWithRealOrEscapedNewlines() {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        java.math.BigInteger expected = ((RSAPrivateKey) keyPair.getPrivate()).getModulus();
        for (String value : new String[] {pem, pem.replace("\n", "\\n")}) {
            HubbleProperties inline = new HubbleProperties("staging", null, null, "c", "a", "w", null, value,
                    "does/not/exist.pem", null, null, null);
            assertThat(JwtSigner.loadKey(inline).getModulus()).isEqualTo(expected);
        }
    }
}
