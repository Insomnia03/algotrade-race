package com.algotrade.trading.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "nse_instruments")
public class NseInstrument {

    @Id
    @Column(name = "instrument_token")
    private Long instrumentToken;

    @Column(name = "tradingsymbol")
    private String tradingSymbol;

    @Column(name = "tick_size")
    private Double tickSize;
}