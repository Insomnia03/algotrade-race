package com.algotrade.trading.repository;

import com.algotrade.trading.entity.TradeMonitor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TradeMonitorRepository extends JpaRepository<TradeMonitor, Long> {
    List<TradeMonitor> findByStatusIn(List<String> statuses);
    List<TradeMonitor> findByTradingSymbol(String tradingSymbol);
    Optional<TradeMonitor> findTopByTradingSymbolAndStatusIn(String tradingSymbol, List<String> statuses);
}