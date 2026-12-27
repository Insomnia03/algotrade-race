package com.algotrade.market.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.algotrade.market.entity.TradeMonitor;

public interface TradeMonitorRepository extends JpaRepository<TradeMonitor, Long> {
    

    List<TradeMonitor> findByStatus(String status);
    List<TradeMonitor> findByTradingSymbol(String tradingSymbol);
}
