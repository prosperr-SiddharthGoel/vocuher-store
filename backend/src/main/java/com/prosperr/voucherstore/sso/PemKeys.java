package com.prosperr.voucherstore.sso;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** Loads an RSA private key from a PKCS#8 PEM file ("-----BEGIN PRIVATE KEY-----"). */
public final class PemKeys {
    private static final String PKCS8_HEADER = "-----BEGIN PRIVATE KEY-----";
    private static final String PKCS8_FOOTER = "-----END PRIVATE KEY-----";
    private static final String PKCS1_HEADER = "-----BEGIN RSA PRIVATE KEY-----";

    private PemKeys() {
    }

    public static RSAPrivateKey loadRsaPrivateKey(Path path) {
        String pem;
        try {
            pem = Files.readString(path, StandardCharsets.US_ASCII);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read JWT private key at '" + path.toAbsolutePath()
                    + "'. Set HUBBLE_JWT_PRIVATE_KEY_PATH in backend/.env.", exception);
        }
        return parseRsaPrivateKey(pem);
    }

    public static RSAPrivateKey parseRsaPrivateKey(String pem) {
        if (pem.contains(PKCS1_HEADER)) {
            throw new IllegalStateException("JWT private key is in PKCS#1 format. Convert it with: "
                    + "openssl pkcs8 -topk8 -nocrypt -in private_key.pem -out private_key_pkcs8.pem");
        }
        int start = pem.indexOf(PKCS8_HEADER);
        int end = pem.indexOf(PKCS8_FOOTER);
        if (start < 0 || end < start) {
            throw new IllegalStateException("JWT private key is not a PKCS#8 PEM (expected " + PKCS8_HEADER + ").");
        }
        String base64 = pem.substring(start + PKCS8_HEADER.length(), end).replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(base64);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (IllegalArgumentException | GeneralSecurityException | ClassCastException exception) {
            throw new IllegalStateException("JWT private key could not be parsed as an RSA PKCS#8 key.", exception);
        }
    }
}
