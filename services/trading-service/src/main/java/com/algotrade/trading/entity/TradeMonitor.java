package com.algotrade.trading.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "trade_monitor")
public class TradeMonitor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id")
    private String orderId;

    @Column(name = "trading_symbol")
    private String tradingSymbol;

    private Integer quantity;

    private String direction;

    @Column(name = "entry_price")
    private Double entryPrice;

    @Column(name = "target_price")
    private Double targetPrice;

    @Column(name = "initial_stoploss")
    private Double initialStoploss;

    @Column(name = "trailing_stoploss")
    private Double trailingStoploss;

    @Column(name = "current_market_price")
    private Double currentMarketPrice;

    private String status;

    @Column(name = "exit_price")
    private Double exitPrice;

    @Column(name = "exit_reason")
    private String exitReason;

    @Column(name = "strategy_name")
    private String strategyName;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}