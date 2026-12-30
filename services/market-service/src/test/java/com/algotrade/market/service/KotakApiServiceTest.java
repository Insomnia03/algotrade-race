package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.config.KotakProperties;
import com.algotrade.market.entity.KotakToken;
import com.algotrade.market.entity.TradingSettings;
import com.algotrade.market.repository.KotakTokenRepository;
import com.algotrade.market.repository.TradingSettingsRepository;

class KotakApiServiceTest {

    private KotakProperties properties;
    private TradingSettingsRepository settingsRepository;
    private KotakTokenRepository tokenRepository;
    private KotakApiService service;
    private HttpServer server;
    private int orderStatus;
    private String positionsResponse;
    private String orderResponse;
    private final AtomicReference<String> orderBody = new AtomicReference<>();
    private final AtomicReference<String> sidHeader = new AtomicReference<>();
    private final AtomicReference<String> authHeader = new AtomicReference<>();
    private final AtomicReference<String> authorizationHeader = new AtomicReference<>();
    private final AtomicReference<String> neofinHeader = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/order", exchange -> {
            orderBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            captureHeaders(exchange);
            respond(exchange, orderStatus, orderResponse);
        });
        server.createContext("/positions", exchange ->
            respond(exchange, 200, positionsResponse));
        server.start();

        properties = new KotakProperties();
        properties.setPlaceOrderLink("http://127.0.0.1:" + server.getAddress().getPort() + "/order");
        properties.setPositionsLink("http://127.0.0.1:" + server.getAddress().getPort() + "/positions");
        properties.setAccept("application/json");
        properties.setContentType("application/x-www-form-urlencoded");
        settingsRepository = mock(TradingSettingsRepository.class);
        tokenRepository = mock(KotakTokenRepository.class);
        when(settingsRepository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());
        when(tokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()).thenReturn(Optional.of(
            KotakToken.builder().sid("saved-sid").auth("saved-auth")
                .authorization("saved-authorization").neofinKey("saved-neofin").build()));
        orderStatus = 200;
        positionsResponse = "{\"data\":[]}";
        orderResponse = "broker-response";
        service = new KotakApiService(properties, settingsRepository, tokenRepository);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void mockModeReturnsMockOrdersEmptyPositionsAndPlaceholderQuote() {
        properties.setMock(true);

        String bracketOrder = service.placeLimitOrder("INFY", 2, 1500.0, "BUY",
            1450.0, 1600.0, 1501.0);
        String intradayOrder = service.placeIntradayLimitOrder("INFY", 2, 1500.0, "SELL");
        Set<String> positions = service.getAllActivePositions();

        assertTrue(bracketOrder.startsWith("MOCK-ORDER-"));
        assertTrue(intradayOrder.startsWith("MOCK-ORDER-"));
        assertTrue(positions.isEmpty());
        assertEquals("{}", service.getQuote("INFY"));
    }

    @Test
    void demoSettingEnablesMockBehaviorEvenWhenMockPropertyIsFalse() {
        properties.setMock(false);
        when(settingsRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(
            TradingSettings.builder().mode(TradingSettings.TradingMode.DEMO).build()));

        assertTrue(service.placeIntradayLimitOrder("INFY", 1, 100.0, "BUY")
            .startsWith("MOCK-ORDER-"));
    }

    @Test
    void liveSettingDisablesMockBehaviorAndQuoteRemainsUnsupported() {
        properties.setMock(true);
        when(settingsRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(
            TradingSettings.builder().mode(TradingSettings.TradingMode.LIVE).build()));

        assertThrows(UnsupportedOperationException.class, () -> service.getQuote("INFY"));
    }

    @Test
    void liveBracketOrderIsRejectedAsDisabled() {
        enableLiveMode();

        assertThrows(UnsupportedOperationException.class,
            () -> service.placeLimitOrder("INFY", 2, 1500.0, "BUY", 1450.0, 1600.0, 1501.0));
    }

    @Test
    void livePositionsReturnsBothAvailableSymbolFields() {
        enableLiveMode();
        positionsResponse = "{\"data\":[{\"sym\":\"INFY\",\"trdSym\":\"INFY-EQ\"},"
            + "{\"sym\":\"TCS\"}]}";

        assertEquals(Set.of("INFY", "INFY-EQ", "TCS"), service.getAllActivePositions());
    }

    @Test
    void liveOrderReportsNonSuccessfulBrokerResponse() {
        enableLiveMode();
        orderStatus = 400;

        RuntimeException exception = assertThrows(RuntimeException.class,
            () -> service.placeIntradayLimitOrder("INFY", 1, 100.0, "SELL"));

        assertTrue(exception.getMessage().contains("Kotak intraday order failed: 400"));
    }

    @Test
    void liveOrderReturnsKotakOrderIdWhenResponseContainsOne() {
        enableLiveMode();
        orderResponse = "{\"stat\":\"Ok\",\"nOrdNo\":\"KOTAK-123\"}";

        assertEquals("KOTAK-123",
            service.placeIntradayLimitOrder("INFY", 2, 100.0, "BUY"));
    }

    @Test
    void liveOrderReportsUnauthorizedKotakToken() {
        enableLiveMode();
        orderStatus = 403;

        RuntimeException exception = assertThrows(RuntimeException.class,
            () -> service.placeIntradayLimitOrder("INFY", 1, 100.0, "SELL"));

        assertTrue(exception.getMessage().contains("Kotak token expired or unauthorized"));
    }

    private void enableLiveMode() {
        when(settingsRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(
            TradingSettings.builder().mode(TradingSettings.TradingMode.LIVE).build()));
    }

    private void captureHeaders(HttpExchange exchange) {
        sidHeader.set(exchange.getRequestHeaders().getFirst("Sid"));
        authHeader.set(exchange.getRequestHeaders().getFirst("Auth"));
        authorizationHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
        neofinHeader.set(exchange.getRequestHeaders().getFirst("neo-fin-key"));
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, response.length);
        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
