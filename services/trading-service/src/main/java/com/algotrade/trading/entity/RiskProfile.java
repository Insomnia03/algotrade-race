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
@Table(name = "risk_profiles")
public class RiskProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private String side; // BUY, SELL, BOTH

    @Column(name = "risk_amount")
    private Double riskAmount;

    @Column(name = "atr_multiplier")
    private Double atrMultiplier;

    @Column(name = "target1_multiplier")
    private Double target1Multiplier;

    @Column(name = "target2_multiplier")
    private Double target2Multiplier;

    @Column(name = "target3_multiplier")
    private Double target3Multiplier;

    @Column(name = "trail_stop_loss")
    private Double trailStopLoss;

    @Column(name = "is_default")
    private Boolean isDefault;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}