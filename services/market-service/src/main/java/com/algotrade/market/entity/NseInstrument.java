package com.algotrade.market.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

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

    @Column(name = "exchange_token")
    private Long exchangeToken;

    @Column(name = "tradingsymbol")
    private String tradingSymbol;

    private String name;

    @Column(name = "last_price")
    private Double lastPrice;

    private LocalDate expiry;

    private String strike;

    @Column(name = "tick_size")
    private Double tickSize;

    @Column(name = "lot_size")
    private Integer lotSize;

    @Column(name = "instrument_type")
    private String instrumentType;

    private String segment;

    private String exchange;
}