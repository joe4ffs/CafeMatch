package com.cafematch.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** Exercises the legacy HS256 path end to end; the JWKS path shares the same validators. */
class SupabaseJwtDecoderTest {

    private static final String URL = "https://abcd1234.supabase.co";
    private static final String SECRET = "super-secret-jwt-token-with-at-least-32-characters-long";

    private final JwtDecoder decoder = new SecurityConfig().jwtDecoder(new SupabaseProperties(URL, SECRET));

    @Test
    void acceptsValidSupabaseUserToken() throws Exception {
        var jwt = decoder.decode(token(SECRET, URL + "/auth/v1", "authenticated", Instant.now().plusSeconds(600)));
        assertThat(jwt.getSubject()).isEqualTo("7a3c3f9e-1b2d-4c5e-8f90-123456789abc");
    }

    @Test
    void rejectsWrongIssuer() {
        assertThatThrownBy(() -> decoder.decode(token(SECRET, "https://evil.supabase.co/auth/v1", "authenticated",
                Instant.now().plusSeconds(600)))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsAnonymousRoleToken() {
        assertThatThrownBy(() -> decoder.decode(token(SECRET, URL + "/auth/v1", "anon", Instant.now().plusSeconds(600))))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredToken() {
        assertThatThrownBy(() -> decoder.decode(token(SECRET, URL + "/auth/v1", "authenticated",
                Instant.now().minusSeconds(3600)))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsForgedSignature() {
        assertThatThrownBy(() -> decoder.decode(token("another-secret-that-is-also-32-characters-long!!", URL + "/auth/v1",
                "authenticated", Instant.now().plusSeconds(600)))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsEverythingWhenAuthIsNotConfigured() {
        JwtDecoder off = new SecurityConfig().jwtDecoder(new SupabaseProperties("", null));
        assertThatThrownBy(() -> off.decode(token(SECRET, URL + "/auth/v1", "authenticated", Instant.now().plusSeconds(600))))
                .isInstanceOf(JwtException.class);
    }

    private static String token(String secret, String issuer, String audience, Instant expires) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("7a3c3f9e-1b2d-4c5e-8f90-123456789abc")
                .issuer(issuer)
                .audience(List.of(audience))
                .issueTime(Date.from(expires.minusSeconds(3600)))
                .expirationTime(Date.from(expires))
                .claim("role", audience)
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret.getBytes()));
        return jwt.serialize();
    }
}
