package com.algotrade.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import com.algotrade.gateway.exception.GlobalExceptionHandler;
import com.algotrade.gateway.filter.CorrelationIdFilter;
import com.algotrade.gateway.filter.JwtAuthenticationFilter;
import com.algotrade.gateway.security.JwtTokenValidator;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.MalformedJwtException;
import reactor.core.publisher.Mono;

class GatewayFiltersTest {

    private static final Pattern UUID_PATTERN = Pattern.compile(
        "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
    );

    private JwtTokenValidator tokenValidator;
    private JwtAuthenticationFilter jwtFilter;
    private GlobalExceptionHandler errorHandler;

    @BeforeEach
    void setUp() {
        tokenValidator = mock(JwtTokenValidator.class);
        errorHandler = new GlobalExceptionHandler(new tools.jackson.databind.ObjectMapper());
        jwtFilter = new JwtAuthenticationFilter(tokenValidator, errorHandler);
    }

    @Test
    void missingCookieAndAuthorizationHeaderReturnsUnauthorizedJson() {
        MockServerWebExchange exchange = exchangeWithAuthorization(null);

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        assertError(exchange, HttpStatus.UNAUTHORIZED, "Missing JWT cookie or Authorization header");
    }

    @Test
    void malformedAuthorizationHeaderReturnsUnauthorizedJson() {
        MockServerWebExchange exchange = exchangeWithAuthorization("Basic token");

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        assertError(exchange, HttpStatus.UNAUTHORIZED, "Missing JWT cookie or Authorization header");
    }

    @Test
    void authenticatesUsingJwtCookieAndForwardsVerifiedIdentity() {
        Claims tokenClaims = claims("alice@example.com", "USER");
        when(tokenValidator.validateAndExtractClaims("cookie-token")).thenReturn(tokenClaims);
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/market/quotes")
                .cookie(new HttpCookie("jwt_token", "cookie-token"))
                .build()
        );
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config(), forwardedExchange).block();

        assertNotNull(forwardedExchange.get());
        assertEquals("alice@example.com", forwardedExchange.get().getRequest().getHeaders()
            .getFirst(JwtAuthenticationFilter.AUTH_USER_HEADER));
        assertEquals("USER", forwardedExchange.get().getRequest().getHeaders()
            .getFirst(JwtAuthenticationFilter.AUTH_ROLE_HEADER));
    }

    @Test
    void jwtCookieTakesPrecedenceOverBearerHeader() {
        Claims tokenClaims = claims("alice@example.com", "USER");
        when(tokenValidator.validateAndExtractClaims("cookie-token")).thenReturn(tokenClaims);
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/market/quotes")
                .cookie(new HttpCookie("jwt_token", "cookie-token"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer header-token")
                .build()
        );

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        verify(tokenValidator).validateAndExtractClaims("cookie-token");
        verify(tokenValidator, never()).validateAndExtractClaims("header-token");
    }

    @Test
    void fallsBackToBearerHeaderWhenJwtCookieIsAbsent() {
        Claims tokenClaims = claims("alice@example.com", "USER");
        when(tokenValidator.validateAndExtractClaims("header-token")).thenReturn(tokenClaims);
        MockServerWebExchange exchange = exchangeWithAuthorization("Bearer header-token");
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config(), forwardedExchange).block();

        assertNotNull(forwardedExchange.get());
        verify(tokenValidator).validateAndExtractClaims("header-token");
    }

    @Test
    void invalidTokenReturnsUnauthorizedJson() {
        when(tokenValidator.validateAndExtractClaims("bad-token"))
            .thenThrow(new MalformedJwtException("invalid token"));
        MockServerWebExchange exchange = exchangeWithAuthorization("Bearer bad-token");

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        assertError(exchange, HttpStatus.UNAUTHORIZED, "Invalid JWT token");
    }

    @Test
    void expiredTokenReturnsUnauthorizedJson() {
        when(tokenValidator.validateAndExtractClaims("expired-token"))
            .thenThrow(new io.jsonwebtoken.ExpiredJwtException(null, null, "expired"));
        MockServerWebExchange exchange = exchangeWithAuthorization("Bearer expired-token");

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        assertError(exchange, HttpStatus.UNAUTHORIZED, "JWT token has expired");
    }

    @Test
    void tokenWithoutSubjectOrRoleReturnsUnauthorizedJson() {
        Claims claims = claims(null, "USER");
        when(tokenValidator.validateAndExtractClaims("token")).thenReturn(claims);
        MockServerWebExchange exchange = exchangeWithAuthorization("Bearer token");

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        assertError(exchange, HttpStatus.UNAUTHORIZED, "Token is missing required identity claims");
    }

    @Test
    void tokenWithoutRoleReturnsUnauthorizedJson() {
        Claims claims = claims("alice@example.com", null);
        when(tokenValidator.validateAndExtractClaims("token")).thenReturn(claims);
        MockServerWebExchange exchange = exchangeWithAuthorization("Bearer token");

        applyJwtFilter(exchange, new JwtAuthenticationFilter.Config()).block();

        assertError(exchange, HttpStatus.UNAUTHORIZED, "Token is missing required identity claims");
    }

    @Test
    void disallowedRoleReturnsForbiddenJson() {
        Claims tokenClaims = claims("alice@example.com", "USER");
        when(tokenValidator.validateAndExtractClaims("token"))
            .thenReturn(tokenClaims);
        JwtAuthenticationFilter.Config config = new JwtAuthenticationFilter.Config();
        config.setRequiredRoles("PREMIUM_USER, ADMIN");
        MockServerWebExchange exchange = exchangeWithAuthorization("Bearer token");

        applyJwtFilter(exchange, config).block();

        assertError(exchange, HttpStatus.FORBIDDEN, "Insufficient permissions to access this resource");
    }

    @Test
    void allowedRoleForwardsRequestWithVerifiedIdentityHeaders() {
        Claims tokenClaims = claims("alice@example.com", "ADMIN");
        when(tokenValidator.validateAndExtractClaims("token"))
            .thenReturn(tokenClaims);
        JwtAuthenticationFilter.Config config = new JwtAuthenticationFilter.Config();
        config.setRequiredRoles("PREMIUM_USER, ADMIN");
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/trading/algo/run")
                .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                .header(JwtAuthenticationFilter.AUTH_USER_HEADER, "attacker")
                .header(JwtAuthenticationFilter.AUTH_ROLE_HEADER, "ADMIN")
                .build()
        );
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();

        applyJwtFilter(exchange, config, forwardedExchange).block();

        assertNotNull(forwardedExchange.get());
        assertEquals("alice@example.com", forwardedExchange.get().getRequest().getHeaders()
            .getFirst(JwtAuthenticationFilter.AUTH_USER_HEADER));
        assertEquals("ADMIN", forwardedExchange.get().getRequest().getHeaders()
            .getFirst(JwtAuthenticationFilter.AUTH_ROLE_HEADER));
    }

    @Test
    void emptyAllowedRolesAllowAnyValidRole() {
        Claims tokenClaims = claims("alice@example.com", "USER");
        when(tokenValidator.validateAndExtractClaims("token"))
            .thenReturn(tokenClaims);
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();

        applyJwtFilter(
            exchangeWithAuthorization("Bearer token"),
            new JwtAuthenticationFilter.Config(),
            forwardedExchange
        ).block();

        assertNotNull(forwardedExchange.get());
    }

    @Test
    void correlationFilterPreservesProvidedIdOnRequestAndResponse() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/market/quotes")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "request-123")
                .build()
        );
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        CorrelationIdFilter filter = new CorrelationIdFilter();

        filter.filter(exchange, forwarded -> {
            forwardedExchange.set(forwarded);
            return Mono.empty();
        }).block();

        assertEquals("request-123", forwardedExchange.get().getRequest().getHeaders()
            .getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER));
        assertEquals("request-123", exchange.getResponse().getHeaders()
            .getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER));
    }

    @Test
    void correlationFilterGeneratesIdWhenMissing() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/market/quotes").build()
        );
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        CorrelationIdFilter filter = new CorrelationIdFilter();

        filter.filter(exchange, forwarded -> {
            forwardedExchange.set(forwarded);
            return Mono.empty();
        }).block();

        String requestId = forwardedExchange.get().getRequest().getHeaders()
            .getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
        String responseId = exchange.getResponse().getHeaders()
            .getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
        assertNotNull(requestId);
        assertTrue(UUID_PATTERN.matcher(requestId).matches());
        assertEquals(requestId, responseId);
    }

    private Mono<Void> applyJwtFilter(
        MockServerWebExchange exchange,
        JwtAuthenticationFilter.Config config
    ) {
        return applyJwtFilter(exchange, config, new AtomicReference<>());
    }

    private Mono<Void> applyJwtFilter(
        MockServerWebExchange exchange,
        JwtAuthenticationFilter.Config config,
        AtomicReference<ServerWebExchange> forwardedExchange
    ) {
        GatewayFilter filter = jwtFilter.apply(config);
        return filter.filter(exchange, forwarded -> {
            forwardedExchange.set(forwarded);
            return Mono.empty();
        });
    }

    private MockServerWebExchange exchangeWithAuthorization(String authorization) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/market/quotes");
        if (authorization != null) {
            request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return MockServerWebExchange.from(request.build());
    }

    private Claims claims(String subject, String role) {
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(subject);
        when(claims.get("role", String.class)).thenReturn(role);
        return claims;
    }

    private void assertError(MockServerWebExchange exchange, HttpStatus status, String message) {
        assertEquals(status, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getHeaders().getContentType()
            .isCompatibleWith(org.springframework.http.MediaType.APPLICATION_JSON));
        String body = exchange.getResponse().getBodyAsString().block();
        assertNotNull(body);
        assertTrue(body.contains("\"status\":" + status.value()));
        assertTrue(body.contains("\"message\":\"" + message + "\""));
    }
}
