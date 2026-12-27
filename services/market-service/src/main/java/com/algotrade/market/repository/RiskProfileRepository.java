package com.algotrade.market.repository;

import com.algotrade.market.entity.RiskProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface RiskProfileRepository extends JpaRepository<RiskProfile, Long> {
    Optional<RiskProfile> findByName(String name);
    Optional<RiskProfile> findTopByIsDefaultTrueAndIsActiveTrue();
    List<RiskProfile> findByIsActiveTrue();
}