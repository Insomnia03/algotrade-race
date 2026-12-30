package com.algotrade.trading.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.trading.config.KotakProperties;
import com.algotrade.trading.entity.KotakToken;
import com.algotrade.trading.entity.TradingSettings;
import com.algotrade.trading.repository.KotakTokenRepository;
import com.algotrade.trading.repository.TradingSettingsRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class KotakApiServiceTest {

    private KotakProperties properties;
    private TradingSettingsRepository settingsRepository;
    private KotakTokenRepository tokenRepository;
    private KotakApiService service;
    private HttpServer server;
    private String positionsBody;
    private String orderResponse;
    private int responseStatus;
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> sidHeader = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/order", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            sidHeader.set(exchange.getRequestHeaders().getFirst("Sid"));
            respond(exchange, responseStatus, orderResponse);
        });
        server.createContext("/positions", exchange -> respond(exchange, responseStatus, positionsBody));
        server.start();

        properties = new KotakProperties();
        properties.setPlaceOrderLink("http://127.0.0.1:" + server.getAddress().getPort() + "/order");
        properties.setPositionsLink("http://127.0.0.1:" + server.getAddress().getPort() + "/positions");
        properties.setAccept("application/json");
        properties.setContentType("application/x-www-form-urlencoded");
        properties.setMock(true);
        settingsRepository = mock(TradingSettingsRepository.class);
        tokenRepository = mock(KotakTokenRepository.class);
        when(settingsRepository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());
        when(tokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()).thenReturn(Optional.of(
            KotakToken.builder().sid("active-sid").auth("active-auth")
                .authorization("active-authorization").neofinKey("active-key").build()));
        positionsBody = "{\"data\":[]}";
        orderResponse = "accepted-order";
        responseStatus = 200;
        service = new KotakApiService(properties, settingsRepository, tokenRepository);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void mockModeReturnsMockExitAndEmptyPositions() {
        assertTrue(service.placeIntradayLimitOrder("INFY-EQ", 3, 100.0, "SELL")
            .startsWith("MOCK-EXIT-"));
        assertTrue(service.getActivePositionQuantities().isEmpty());
    }

    @Test
    void liveOrderUsesStoredTokenAndReturnsBrokerResponse() {
        enableLiveMode();

        assertEquals("accepted-order",
            service.placeIntradayLimitOrder("INFY-EQ", 3, 100.0, "SELL"));

        assertTrue(requestBody.get().contains("\"pc\":\"MIS\""));
        assertTrue(requestBody.get().contains("\"tt\":\"S\""));
        assertEquals("active-sid", sidHeader.get());
    }

    @Test
    void livePositionsParseNetQuantitiesUnderBothSymbolKeys() {
        enableLiveMode();
        positionsBody = "{\"data\":[{\"sym\":\"INFY\",\"trdSym\":\"INFY-EQ\","
            + "\"flBuyQty\":\"10\",\"flSellQty\":\"3\",\"cfBuyQty\":\"2\",\"cfSellQty\":\"1\"},"
            + "{\"sym\":\"TCS\",\"flBuyQty\":\"bad\"}]}";

        Map<String, Integer> quantities = service.getActivePositionQuantities();

        assertEquals(8, quantities.get("INFY"));
        assertEquals(8, quantities.get("INFY-EQ"));
        assertEquals(0, quantities.get("TCS"));
    }

    @Test
    void livePositionsIncludeDetailsAndCalculateAveragePrice() {
        enableLiveMode();
        positionsBody = "{\"data\":[{\"sym\":\"INFY\",\"trdSym\":\"INFY-EQ\",\"tok\":\"123.0\","
            + "\"flBuyQty\":\"10\",\"flSellQty\":\"2\",\"cfBuyQty\":\"0\",\"cfSellQty\":\"0\","
            + "\"buyAmt\":\"1200\",\"sellAmt\":\"180\",\"cfBuyAmt\":\"0\",\"cfSellAmt\":\"0\","
            + "\"multiplier\":\"1\",\"genNum\":\"1\",\"genDen\":\"1\",\"prcNum\":\"1\","
            + "\"prcDen\":\"1\",\"precision\":\"2\",\"lotSz\":\"1\"}]}";

        var positions = service.getActivePositions();

        assertEquals(1, positions.size());
        assertEquals("INFY", positions.get(0).getSymbol());
        assertEquals("INFY-EQ", positions.get(0).getTradingSymbol());
        assertEquals(8, positions.get(0).getNetQty());
        assertEquals(120.0, positions.get(0).getAvgPrice());
        assertEquals(123L, positions.get(0).getInstrumentToken());
    }

    @Test
    void livePositionsOmitFullyClosedPositions() {
        enableLiveMode();
        positionsBody = "{\"data\":[{\"sym\":\"INFY\",\"flBuyQty\":\"5\",\"flSellQty\":\"5\"}]}";

        assertTrue(service.getActivePositions().isEmpty());
    }

    @Test
    void successfulOrderExtractsKotakOrderIdWhenPresent() {
        enableLiveMode();
        orderResponse = "{\"stat\":\"Ok\",\"nOrdNo\":\"ORD-12345\"}";

        assertEquals("{\"stat\":\"Ok\",\"nOrdNo\":\"ORD-12345\"}",
            service.placeIntradayLimitOrder("INFY-EQ", 3, 100.0, "SELL"));
    }

    @Test
    void nonSuccessfulOrderResponseIsSurfaced() {
        enableLiveMode();
        responseStatus = 403;

        RuntimeException exception = assertThrows(RuntimeException.class,
            () -> service.placeIntradayLimitOrder("INFY-EQ", 1, 100.0, "BUY"));

        assertTrue(exception.getMessage().contains("Kotak intraday order failed: 403"));
    }

    private void enableLiveMode() {
        when(settingsRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(
            TradingSettings.builder().mode(TradingSettings.TradingMode.LIVE).build()));
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, response.length);
        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
