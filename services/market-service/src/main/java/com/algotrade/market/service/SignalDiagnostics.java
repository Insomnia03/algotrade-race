package com.algotrade.market.service;

import java.util.Map;

final class SignalDiagnostics {

    private SignalDiagnostics() {
    }

    static String serialize(Map<String, ?> diagnostics) {
        StringBuilder details = new StringBuilder();
        diagnostics.forEach((key, value) ->
                details.append(key).append(": ").append(value).append(System.lineSeparator()));
        return details.toString();
    }
}
