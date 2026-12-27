package com.algotrade.market.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.algotrade.market.entity.VolumeAnalysis;

public interface VolumeAnalysisRepository extends JpaRepository<VolumeAnalysis, Long> {

    List<VolumeAnalysis> findByTimeInterval(String timeInterval);
    List<VolumeAnalysis> findByStockSymbol(String stockSymbol);

}
