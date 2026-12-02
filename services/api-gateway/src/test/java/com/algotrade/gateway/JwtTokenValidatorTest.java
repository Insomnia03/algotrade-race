package com.algotrade.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.gateway.config.JwtProperties;
import com.algotrade.gateway.security.JwtTokenValidator;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

class JwtTokenValidatorTest {

    private static final String SECRET =
        "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";

    private SecretKey signingKey;
    private JwtTokenValidator validator;

    @BeforeEach
    void setUp() {
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        validator = new JwtTokenValidator(new JwtProperties(SECRET));
    }

    @Test
    void validSignedTokenReturnsClaims() {
        String token = token(signingKey, Instant.now().plusSeconds(60));

        Claims claims = validator.validateAndExtractClaims(token);

        assertEquals("alice@example.com", claims.getSubject());
        assertEquals("USER", claims.get("role", String.class));
    }

    @Test
    void tokenSignedWithDifferentKeyIsRejected() {
        SecretKey anotherKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(
            "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5971"
        ));
        String token = token(anotherKey, Instant.now().plusSeconds(60));

        assertThrows(RuntimeException.class, () -> validator.validateAndExtractClaims(token));
    }

    @Test
    void expiredTokenIsRejected() {
        String token = token(signingKey, Instant.now().minusSeconds(60));

        assertThrows(io.jsonwebtoken.ExpiredJwtException.class,
            () -> validator.validateAndExtractClaims(token));
    }

    private String token(SecretKey key, Instant expiration) {
        return Jwts.builder()
            .subject("alice@example.com")
            .claim("role", "USER")
            .expiration(Date.from(expiration))
            .signWith(key)
            .compact();
    }
}
