package com.prosperr.voucherstore.sso;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.prosperr.voucherstore.config.HubbleProperties;
import com.prosperr.voucherstore.employee.Employee;
import java.nio.file.Path;
import java.security.interfaces.RSAPrivateKey;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Signs Hubble JWT SSO tokens: RS256, iss = clientId, sub = employee id, exp = iat + 60 seconds.
 * A new token is minted for every SDK open; tokens are never cached or reused.
 */
@Component
public class JwtSigner {
    public static final long TOKEN_TTL_SECONDS = 60;

    private final Supplier<RSAPrivateKey> keySupplier;
    private final HubbleProperties properties;
    private final Clock clock;
    private volatile RSASSASigner signer;

    @Autowired
    public JwtSigner(HubbleProperties properties) {
        this(() -> loadKey(properties), properties, Clock.systemUTC());
    }

    /** HUBBLE_JWT_PRIVATE_KEY (PEM text, used on hosted deployments) wins over HUBBLE_JWT_PRIVATE_KEY_PATH. */
    static RSAPrivateKey loadKey(HubbleProperties properties) {
        if (properties.hasInlinePrivateKey()) {
            // Some dashboards store multi-line values with literal "\n"; accept both forms.
            return PemKeys.parseRsaPrivateKey(properties.jwtPrivateKey().replace("\\n", "\n"));
        }
        return PemKeys.loadRsaPrivateKey(Path.of(properties.jwtPrivateKeyPath()));
    }

    JwtSigner(Supplier<RSAPrivateKey> keySupplier, HubbleProperties properties, Clock clock) {
        this.keySupplier = keySupplier;
        this.properties = properties;
        this.clock = clock;
    }

    public String sign(Employee employee) {
        if (HubbleProperties.isBlank(properties.clientId())) {
            throw new IllegalStateException("HUBBLE_CLIENT_ID is not set; it is required as the JWT issuer.");
        }
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .subject(employee.getId())
                .issuer(properties.clientId())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plusSeconds(TOKEN_TTL_SECONDS)))
                .jwtID(UUID.randomUUID().toString())
                .claim("phoneNumber", employee.getPhoneNumber());
        if (!HubbleProperties.isBlank(employee.getName())) {
            claims.claim("name", employee.getName());
        }
        if (!HubbleProperties.isBlank(employee.getEmail())) {
            claims.claim("email", employee.getEmail());
        }

        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build(),
                claims.build());
        try {
            jwt.sign(signer());
        } catch (JOSEException exception) {
            throw new IllegalStateException("Failed to sign Hubble SSO token", exception);
        }
        return jwt.serialize();
    }

    private RSASSASigner signer() {
        RSASSASigner current = signer;
        if (current == null) {
            synchronized (this) {
                if (signer == null) {
                    signer = new RSASSASigner(keySupplier.get());
                }
                current = signer;
            }
        }
        return current;
    }
}
