package com.algotrade.market.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class KotakTokenStatusResponse {
    private boolean active;
    private String sidMasked;
    private String authMasked;
    private String authorizationMasked;
    private String neofinKey;
    private LocalDateTime updatedAt;
}