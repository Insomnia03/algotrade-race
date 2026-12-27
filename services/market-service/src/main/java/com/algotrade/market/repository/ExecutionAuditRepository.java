package com.algotrade.market.repository;

import com.algotrade.market.entity.ExecutionAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExecutionAuditRepository extends JpaRepository<ExecutionAudit, Long> {
    List<ExecutionAudit> findTop200ByOrderByIdDesc();
}