package com.algotrade.market.repository;

import com.algotrade.market.entity.FilterConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FilterConfigRepository extends JpaRepository<FilterConfig, Long> {
    Optional<FilterConfig> findByFilterName(String filterName);
}