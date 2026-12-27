package com.algotrade.trading.repository;

import com.algotrade.trading.entity.ExecutionAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExecutionAuditRepository extends JpaRepository<ExecutionAudit, Long> {
    List<ExecutionAudit> findTop200ByOrderByIdDesc();
}