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
@Table(name = "zerodha_tokens")
public class ZerodhaToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "api_key")
    private String apiKey;

    @Column(name = "api_secret")
    private String apiSecret;

    @Column(name = "access_token", length = 1000)
    private String accessToken;

    @Column(name = "public_token", length = 1000)
    private String publicToken;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "login_time")
    private LocalDateTime loginTime;
}