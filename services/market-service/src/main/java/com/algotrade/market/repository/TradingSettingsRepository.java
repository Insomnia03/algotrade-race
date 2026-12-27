package com.algotrade.market.repository;

import com.algotrade.market.entity.TradingSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TradingSettingsRepository extends JpaRepository<TradingSettings, Long> {
    Optional<TradingSettings> findTopByOrderByIdAsc();
}