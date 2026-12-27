package com.algotrade.trading.service;

import com.algotrade.trading.entity.ExecutionAudit;
import com.algotrade.trading.entity.TradeMonitor;
import com.algotrade.trading.repository.ExecutionAuditRepository;
import com.algotrade.trading.repository.TradeMonitorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncAuditService {

    private final ExecutionAuditRepository auditRepository;
    private final TradeMonitorRepository tradeMonitorRepository;

    @Async
    public void saveExitAudit(String symbol, Double price, Double flowScore,
                              String status, String details) {
        try {
            auditRepository.save(ExecutionAudit.builder()
                    .tradingSymbol(symbol)
                    .eventType("EXIT_ORDER")
                    .triggerPrice(price)
                    .orderFlowScore(flowScore)
                    .status(status)
                    .details(details)
                    .build());
        } catch (Exception e) {
            log.error("Failed to save exit audit for {}", symbol, e);
        }
    }

    @Async
    public void finalizeTradeMonitor(String symbol, Double exitPrice, String exitReason,
                                     double finalTrailingStopLoss, String status) {
        try {
            Optional<TradeMonitor> opt = tradeMonitorRepository
                    .findTopByTradingSymbolAndStatusIn(symbol, java.util.List.of("PENDING", "ACTIVE", "PARTIAL_EXIT"));

            opt.ifPresent(tm -> {
                tm.setStatus(status);
                tm.setExitPrice(exitPrice);
                tm.setExitReason(exitReason);
                tm.setTrailingStoploss(finalTrailingStopLoss);
                tradeMonitorRepository.save(tm);
            });
        } catch (Exception e) {
            log.error("Failed to finalize trade monitor for {}", symbol, e);
        }
    }
}