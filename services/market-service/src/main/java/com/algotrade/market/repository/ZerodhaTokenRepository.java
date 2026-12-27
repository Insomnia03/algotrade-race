package com.algotrade.market.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.algotrade.market.entity.ZerodhaToken;

public interface ZerodhaTokenRepository extends JpaRepository<ZerodhaToken, Long> {

    Optional<ZerodhaToken> findTopByIsActiveTrueOrderByLoginTimeDesc();
    
}
