package com.algotrade.gateway.security;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

import com.algotrade.gateway.config.JwtProperties;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Component 
public class JwtTokenValidator {
    private final SecretKey signingKey;
    public JwtTokenValidator(JwtProperties JwtProperties) {
        byte[] keyBytes = Decoders.BASE64.decode(JwtProperties.secretKey());
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public Claims validateAndExtractClaims(String token) {
        return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    
}
