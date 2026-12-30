package com.algotrade.trading.service;

import com.algotrade.trading.entity.ExecutionAudit;
import com.algotrade.trading.repository.ExecutionAuditRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncAuditService {

    private final ExecutionAuditRepository auditRepository;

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
}