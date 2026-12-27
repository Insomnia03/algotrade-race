package com.algotrade.market.repository;

import com.algotrade.market.entity.KotakToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KotakTokenRepository extends JpaRepository<KotakToken, Long> {
    Optional<KotakToken> findTopByIsActiveTrueOrderByUpdatedAtDesc();
}