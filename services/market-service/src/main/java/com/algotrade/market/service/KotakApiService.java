package com.algotrade.market.service;

import com.algotrade.market.config.KotakProperties;
import com.algotrade.market.entity.KotakToken;
import com.algotrade.market.entity.TradingSettings;
import com.algotrade.market.repository.KotakTokenRepository;
import com.algotrade.market.repository.TradingSettingsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class KotakApiService {

    private final KotakProperties props;
    private final TradingSettingsRepository tradingSettingsRepository;
    private final KotakTokenRepository kotakTokenRepository;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    private boolean isMockMode() {
        return tradingSettingsRepository.findTopByOrderByIdAsc()
                .map(TradingSettings::getMode)
                .map(m -> m == TradingSettings.TradingMode.DEMO)
                .orElse(props.isMock());
    }

    public String getQuote(String symbol) {
    if (isMockMode()) {
        log.info("[MOCK] getQuote symbol={}", symbol);
        return "{}";
    }
    throw new UnsupportedOperationException("Kotak quote not wired yet");
}

    private String getSid() {
        return kotakTokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()
                .map(KotakToken::getSid).filter(s -> !s.isBlank()).orElse(props.getSid());
    }

    private String getAuth() {
        return kotakTokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()
                .map(KotakToken::getAuth).filter(s -> !s.isBlank()).orElse(props.getAuth());
    }

    private String getAuthorization() {
        return kotakTokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()
                .map(KotakToken::getAuthorization).filter(s -> !s.isBlank()).orElse(props.getAuthorization());
    }

    private String getNeofinKey() {
        return kotakTokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()
                .map(KotakToken::getNeofinKey).filter(s -> !s.isBlank()).orElse(props.getNeofinKey());
    }

    public String placeIntradayLimitOrder(
            String symbol, int quantity, Double price, String direction) {

        if (isMockMode()) {
            log.info("[MOCK] placeIntradayLimitOrder symbol={} qty={} price={} side={}",
                    symbol, quantity, price, direction);
            return "MOCK-ORDER-" + System.currentTimeMillis();
        }

        try {
            String jData = String.format(
                    "{\"am\":\"NO\", \"dq\":\"0\", \"es\":\"nse_cm\", \"mp\":\"0\", \"pc\":\"MIS\", \"pf\":\"N\", \"pr\":\"%.2f\", \"pt\":\"L\", \"qt\":\"%d\", \"rt\":\"DAY\", \"tp\":\"0\", \"ts\":\"%s\", \"tt\":\"%s\"}",
                    price, quantity, symbol, "BUY".equals(direction) ? "B" : "S");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(props.getPlaceOrderLink()))
                    .header("accept", props.getAccept())
                    .header("Sid", getSid())
                    .header("Auth", getAuth())
                    .header("neo-fin-key", getNeofinKey())
                    .header("Content-Type", props.getContentType())
                    .header("Authorization", getAuthorization())
                    .POST(HttpRequest.BodyPublishers.ofString("jData=" + jData))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new RuntimeException("Kotak token expired or unauthorized");
            }

            if (response.statusCode() == 200) {
                return extractOrderId(response.body());
            }

            throw new RuntimeException("Kotak intraday order failed: " + response.statusCode() + " - " + response.body());

        } catch (Exception e) {
            throw new RuntimeException("Kotak intraday order error: " + e.getMessage(), e);
        }
    }

    private String extractOrderId(String body) {
        if (body == null) return null;
        String key = "\"nOrdNo\"";
        int i = body.indexOf(key);
        if (i < 0) return body;
        int colon = body.indexOf(':', i);
        if (colon < 0) return body;
        int q1 = body.indexOf('"', colon);
        if (q1 < 0) return body;
        int q2 = body.indexOf('"', q1 + 1);
        if (q2 < 0) return body;
        return body.substring(q1 + 1, q2);
    }

    public Map<String, Integer> getActivePositionQuantities() {
        if (isMockMode()) {
            log.info("[MOCK] getActivePositionQuantities -> empty");
            return new HashMap<>();
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(props.getPositionsLink() + "?sId=server1"))
                    .header("accept", props.getAccept())
                    .header("Sid", getSid())
                    .header("Auth", getAuth())
                    .header("neo-fin-key", getNeofinKey())
                    .header("Content-Type", props.getContentType())
                    .header("Authorization", getAuthorization())
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new RuntimeException("Kotak token expired or unauthorized");
            }

            if (response.statusCode() == 200) {
                return parsePositionQuantities(response.body());
            }

            throw new RuntimeException("Kotak positions failed: " + response.statusCode());

        } catch (Exception e) {
            throw new RuntimeException("Kotak positions error: " + e.getMessage(), e);
        }
    }

    private Map<String, Integer> parsePositionQuantities(String json) {
        Map<String, Integer> result = new HashMap<>();

        int dataIdx = json.indexOf("\"data\"");
        if (dataIdx < 0) return result;

        int arrStart = json.indexOf('[', dataIdx);
        int arrEnd = json.lastIndexOf(']');
        if (arrStart < 0 || arrEnd < 0) return result;

        String array = json.substring(arrStart + 1, arrEnd);
        for (String obj : array.split("\\},")) {
            String sym = extract(obj, "sym");
            String trdSym = extract(obj, "trdSym");

            int flBuy = parseIntSafe(extract(obj, "flBuyQty"));
            int flSell = parseIntSafe(extract(obj, "flSellQty"));
            int cfBuy = parseIntSafe(extract(obj, "cfBuyQty"));
            int cfSell = parseIntSafe(extract(obj, "cfSellQty"));
            int net = (flBuy + cfBuy) - (flSell + cfSell);

            if (sym != null && !sym.isBlank()) result.put(sym, net);
            if (trdSym != null && !trdSym.isBlank()) result.put(trdSym, net);
        }
        return result;
    }

    private String extract(String jsonObj, String key) {
        String pattern = "\"" + key + "\"";
        int i = jsonObj.indexOf(pattern);
        if (i < 0) return null;
        int colon = jsonObj.indexOf(':', i);
        if (colon < 0) return null;
        int q1 = jsonObj.indexOf('"', colon);
        if (q1 < 0) return null;
        int q2 = jsonObj.indexOf('"', q1 + 1);
        if (q2 < 0) return null;
        return jsonObj.substring(q1 + 1, q2);
    }

    private int parseIntSafe(String v) {
        try {
            return v == null ? 0 : Integer.parseInt(v.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    // Bracket method kept but unused (can delete later)
    public String placeLimitOrder(
            String symbol, int quantity, Double price, String direction,
            Double trail, Double target, Double ticker) {

        if (isMockMode()) {
            log.info("[MOCK] placeLimitOrder symbol={} qty={} price={} side={} stop={} target={}",
                    symbol, quantity, price, direction, trail, target);
            return "MOCK-ORDER-" + System.currentTimeMillis();
        }

        throw new UnsupportedOperationException("Bracket order disabled; use MIS limit");
    }

    public Set<String> getAllActivePositions() {
        if (isMockMode()) {
            log.info("[MOCK] getAllActivePositions -> empty");
            return new HashSet<>();
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(props.getPositionsLink() + "?sId=server1"))
                    .header("accept", props.getAccept())
                    .header("Sid", getSid())
                    .header("Auth", getAuth())
                    .header("neo-fin-key", getNeofinKey())
                    .header("Content-Type", props.getContentType())
                    .header("Authorization", getAuthorization())
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                return parseActivePositions(response.body());
            }
            throw new RuntimeException("Kotak positions failed: " + response.statusCode());

        } catch (Exception e) {
            throw new RuntimeException("Kotak positions error: " + e.getMessage(), e);
        }
    }

    private Set<String> parseActivePositions(String json) {
        Set<String> active = new HashSet<>();

        int dataIdx = json.indexOf("\"data\"");
        if (dataIdx < 0) return active;

        int arrStart = json.indexOf('[', dataIdx);
        int arrEnd = json.lastIndexOf(']');
        if (arrStart < 0 || arrEnd < 0) return active;

        String array = json.substring(arrStart + 1, arrEnd);
        for (String obj : array.split("\\},")) {
            String sym = extract(obj, "sym");
            String trdSym = extract(obj, "trdSym");
            if (sym != null && !sym.isBlank()) active.add(sym);
            if (trdSym != null && !trdSym.isBlank()) active.add(trdSym);
        }
        return active;
    }
}