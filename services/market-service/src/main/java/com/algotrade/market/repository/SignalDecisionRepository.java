package com.algotrade.market.repository;

import com.algotrade.market.entity.SignalDecision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SignalDecisionRepository extends JpaRepository<SignalDecision, Long> {
    List<SignalDecision> findTop200ByOrderByIdDesc();
}