package com.algotrade.trading.repository;

import com.algotrade.trading.entity.RiskProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface RiskProfileRepository extends JpaRepository<RiskProfile, Long> {
    Optional<RiskProfile> findByName(String name);
    Optional<RiskProfile> findTopByIsDefaultTrueAndIsActiveTrue();
    List<RiskProfile> findByIsActiveTrue();
}
