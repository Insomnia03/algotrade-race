package com.algotrade.trading.entity;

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
@Table(name = "average_true_range")
public class AverageTrueRange {

    @Id
    @Column(name = "instrument_token")
    private String instrumentToken;

    @Column(name = "true_range")
    private Double trueRange;
}
