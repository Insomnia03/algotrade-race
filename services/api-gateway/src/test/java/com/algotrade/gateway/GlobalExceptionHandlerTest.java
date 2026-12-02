package com.algotrade.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ConnectException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import com.algotrade.gateway.exception.GlobalExceptionHandler;
import com.algotrade.gateway.filter.CorrelationIdFilter;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler(new tools.jackson.databind.ObjectMapper());
    }

    @Test
    void mapsResponseStatusExceptionToItsStatusAndReason() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found"))
            .block();

        assertError(exchange, HttpStatus.NOT_FOUND, "Route not found");
    }

    @Test
    void mapsDownstreamConnectionFailureToServiceUnavailable() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new ConnectException("connection refused")).block();

        assertError(exchange, HttpStatus.SERVICE_UNAVAILABLE,
            "Downstream service is currently unavailable");
    }

    @Test
    void mapsUnexpectedExceptionToInternalServerError() {
        MockServerWebExchange exchange = exchange();

        handler.handle(exchange, new IllegalStateException("internal detail")).block();

        assertError(exchange, HttpStatus.INTERNAL_SERVER_ERROR,
            "An Unexpected gateway error occurred");
    }

    @Test
    void propagatesExceptionWhenResponseIsAlreadyCommitted() {
        MockServerWebExchange exchange = exchange();
        exchange.getResponse().setComplete().block();
        IllegalStateException failure = new IllegalStateException("already committed");

        IllegalStateException actual = org.junit.jupiter.api.Assertions.assertThrows(
            IllegalStateException.class,
            () -> handler.handle(exchange, failure).block()
        );

        assertEquals(failure, actual);
    }

    private MockServerWebExchange exchange() {
        return MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/market/quotes")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "trace-123")
                .build()
        );
    }

    private void assertError(MockServerWebExchange exchange, HttpStatus status, String message) {
        assertEquals(status, exchange.getResponse().getStatusCode());
        String body = exchange.getResponse().getBodyAsString().block();
        assertTrue(body.contains("\"status\":" + status.value()));
        assertTrue(body.contains("\"message\":\"" + message + "\""));
        assertTrue(body.contains("\"correlationId\":\"trace-123\""));
    }
}
