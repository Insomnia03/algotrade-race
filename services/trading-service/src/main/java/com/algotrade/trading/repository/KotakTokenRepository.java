package com.algotrade.trading.repository;

import com.algotrade.trading.entity.KotakToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KotakTokenRepository extends JpaRepository<KotakToken, Long> {
    Optional<KotakToken> findTopByIsActiveTrueOrderByUpdatedAtDesc();
}