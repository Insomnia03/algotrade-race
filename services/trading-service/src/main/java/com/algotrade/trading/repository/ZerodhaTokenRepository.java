package com.algotrade.trading.repository;

import com.algotrade.trading.entity.ZerodhaToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ZerodhaTokenRepository extends JpaRepository<ZerodhaToken, Long> {
    Optional<ZerodhaToken> findTopByIsActiveTrueOrderByLoginTimeDesc();
}