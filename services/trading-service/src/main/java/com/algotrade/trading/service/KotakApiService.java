package com.algotrade.trading.service;

import com.algotrade.trading.config.KotakProperties;
import com.algotrade.trading.dto.KotakPosition;
import com.algotrade.trading.entity.KotakToken;
import com.algotrade.trading.entity.TradingSettings;
import com.algotrade.trading.repository.KotakTokenRepository;
import com.algotrade.trading.repository.TradingSettingsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KotakApiService {

    private final KotakProperties props;
    private final TradingSettingsRepository settingsRepository;
    private final KotakTokenRepository kotakTokenRepository;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    private boolean isMockMode() {
        return settingsRepository.findTopByOrderByIdAsc()
                .map(TradingSettings::getMode)
                .map(m -> m == TradingSettings.TradingMode.DEMO)
                .orElse(props.isMock());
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

    public String placeIntradayLimitOrder(String symbol, int quantity, Double price, String direction) {
        if (isMockMode()) {
            log.info("[MOCK] placeIntradayLimitOrder symbol={} qty={} price={} side={}",
                    symbol, quantity, price, direction);
            return "MOCK-EXIT-" + System.currentTimeMillis();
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
            if (response.statusCode() == 200) {
                return response.body();
            }
            throw new RuntimeException("Kotak intraday order failed: " + response.statusCode() + " - " + response.body());

        } catch (Exception e) {
            throw new RuntimeException("Kotak intraday order error: " + e.getMessage(), e);
        }
    }

    /**
     * Returns symbol -> live quantity map from Kotak positions.
     * Keys include both sym (e.g. RELIANCE) and trdSym (e.g. RELIANCE-EQ).
     */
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
            String sym = extractString(obj, "sym");
            String trdSym = extractString(obj, "trdSym");

            int flBuy = parseIntSafe(extractString(obj, "flBuyQty"));
            int flSell = parseIntSafe(extractString(obj, "flSellQty"));
            int cfBuy = parseIntSafe(extractString(obj, "cfBuyQty"));
            int cfSell = parseIntSafe(extractString(obj, "cfSellQty"));
            int net = (flBuy + cfBuy) - (flSell + cfSell);

            if (sym != null && !sym.isBlank()) result.put(sym, net);
            if (trdSym != null && !trdSym.isBlank()) result.put(trdSym, net);
        }
        return result;
    }

    private String extractString(String jsonObj, String key) {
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

    public java.util.List<KotakPosition> getActivePositions() {
    if (isMockMode()) {
        log.info("[MOCK] getActivePositions -> empty");
        return java.util.List.of();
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
            return parsePositions(response.body());
        }

        throw new RuntimeException("Kotak positions failed: " + response.statusCode());

    } catch (Exception e) {
        throw new RuntimeException("Kotak positions error: " + e.getMessage(), e);
    }
}

private java.util.List<KotakPosition> parsePositions(String json) {
    java.util.List<KotakPosition> result = new java.util.ArrayList<>();

    int dataIdx = json.indexOf("\"data\"");
    if (dataIdx < 0) return result;

    int arrStart = json.indexOf('[', dataIdx);
    int arrEnd = json.lastIndexOf(']');
    if (arrStart < 0 || arrEnd < 0) return result;

    String array = json.substring(arrStart + 1, arrEnd);
    for (String obj : array.split("\\},")) {
        String sym = extract(obj, "sym");
        String trdSym = extract(obj, "trdSym");
        String tokenStr = extract(obj, "tok");

        int flBuy = parseIntSafe(extract(obj, "flBuyQty"));
        int flSell = parseIntSafe(extract(obj, "flSellQty"));
        int cfBuy = parseIntSafe(extract(obj, "cfBuyQty"));
        int cfSell = parseIntSafe(extract(obj, "cfSellQty"));

        double buyAmt = parseDoubleSafe(extract(obj, "buyAmt"));
        double sellAmt = parseDoubleSafe(extract(obj, "sellAmt"));
        double cfBuyAmt = parseDoubleSafe(extract(obj, "cfBuyAmt"));
        double cfSellAmt = parseDoubleSafe(extract(obj, "cfSellAmt"));

        double multiplier = parseDoubleSafe(extract(obj, "multiplier"));
        double genNum = parseDoubleSafe(extract(obj, "genNum"));
        double genDen = parseDoubleSafe(extract(obj, "genDen"));
        double prcNum = parseDoubleSafe(extract(obj, "prcNum"));
        double prcDen = parseDoubleSafe(extract(obj, "prcDen"));
        int precision = parseIntSafe(extract(obj, "precision"));
        double lotSz = parseDoubleSafe(extract(obj, "lotSz"));

        int totalBuy = flBuy + cfBuy;
        int totalSell = flSell + cfSell;
        int netQty = totalBuy - totalSell;

        double totalBuyAmt = buyAmt + cfBuyAmt;
        double totalSellAmt = sellAmt + cfSellAmt;

        double unitFactor = multiplier * (genDen > 0 ? (genNum / genDen) : 1.0)
                * (prcDen > 0 ? (prcNum / prcDen) : 1.0);

        double avgPrice = 0.0;
        if (unitFactor > 0) {
            double buyAvg = totalBuy > 0 ? totalBuyAmt / (totalBuy * unitFactor) : 0.0;
            double sellAvg = totalSell > 0 ? totalSellAmt / (totalSell * unitFactor) : 0.0;
            avgPrice = totalBuy > totalSell ? buyAvg : (totalBuy < totalSell ? sellAvg : 0.0);
        }

        if (precision > 0) {
            double factor = Math.pow(10, precision);
            avgPrice = Math.round(avgPrice * factor) / factor;
        }

        long token = 0L;
        try {
            token = tokenStr != null ? Long.parseLong(tokenStr.replace(".0", "").trim()) : 0L;
        } catch (Exception ignored) {}

        if (sym != null && !sym.isBlank() && netQty != 0) {
            result.add(KotakPosition.builder()
                    .symbol(sym)
                    .tradingSymbol(trdSym)
                    .netQty(netQty)
                    .avgPrice(avgPrice)
                    .lotSize(lotSz)
                    .precision(precision)
                    .instrumentToken(token)
                    .build());
        }
    }

    return result;
}

private double parseDoubleSafe(String v) {
    try {
        return v == null ? 0.0 : Double.parseDouble(v.trim());
    } catch (Exception e) {
        return 0.0;
    }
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

}