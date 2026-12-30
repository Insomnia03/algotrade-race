package com.algotrade.market.service;

import com.algotrade.market.entity.ExecutionAudit;
import com.algotrade.market.entity.SignalDecision;
import com.algotrade.market.repository.ExecutionAuditRepository;
import com.algotrade.market.repository.SignalDecisionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncPersistenceService {

    private final SignalDecisionRepository signalDecisionRepository;
    private final ExecutionAuditRepository executionAuditRepository;

    @Async
    public void saveSignalDecisions(List<SignalDecision> decisions) {
        try {
            signalDecisionRepository.saveAll(decisions);
        } catch (Exception e) {
            log.error("Failed to save signal decisions", e);
        }
    }

    @Async
    public void saveExecutionAudit(ExecutionAudit audit) {
        try {
            executionAuditRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to save execution audit", e);
        }
    }
}