package com.algotrade.market.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "volume_analysis")
public class VolumeAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stock_symbol")
    private String stockSymbol;

    @Column(name = "time_interval")
    private String timeInterval;

    @Column(name = "current_volume_avg")
    private Double currentVolumeAvg;

    @Column(name = "prev_volume_avg")
    private Double prevVolumeAvg;

    @Column(name = "prev_prev_volume_avg")
    private Double prevPrevVolumeAvg;
}