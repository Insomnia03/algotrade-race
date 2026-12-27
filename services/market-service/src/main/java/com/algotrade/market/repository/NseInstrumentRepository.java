package com.algotrade.market.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.algotrade.market.entity.NseInstrument;

public interface NseInstrumentRepository extends JpaRepository<NseInstrument, Long> {

    Optional<NseInstrument> findByInstrumentToken(Long instrumentToken);

    List<NseInstrument> findAllByOrderByInstrumentTokenAsc(String instrumentType, String segment);

    
}
