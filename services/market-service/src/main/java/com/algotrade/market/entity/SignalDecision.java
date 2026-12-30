package com.algotrade.market.entity;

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
@Table(name = "signal_decisions")
public class SignalDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "trading_symbol")
    private String tradingSymbol;

    private String side;

    private Boolean accepted;

    private String reason;

    @Column(name = "order_flow_score")
    private Double orderFlowScore;

    @Column(name = "session_avwap")
    private Double sessionAvwap;

    @Column(name = "impulse_avwap")
    private Double impulseAvwap;

    @Column(name = "fvg_low")
    private Double fvgLow;

    @Column(name = "fvg_high")
    private Double fvgHigh;

    @Column(name = "debug_details", columnDefinition = "TEXT")
    private String debugDetails;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}