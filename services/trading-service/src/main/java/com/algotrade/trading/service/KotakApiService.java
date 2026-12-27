package com.algotrade.trading.service;

import com.algotrade.trading.config.KotakProperties;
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
}