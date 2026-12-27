package com.algotrade.trading.repository;

import com.algotrade.trading.entity.NseInstrument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NseInstrumentRepository extends JpaRepository<NseInstrument, Long> {
    Optional<NseInstrument> findByTradingSymbol(String tradingSymbol);
}