package com.algotrade.market.config;

import com.algotrade.market.entity.FilterConfig;
import com.algotrade.market.entity.RiskProfile;
import com.algotrade.market.entity.TradingSettings;
import com.algotrade.market.repository.FilterConfigRepository;
import com.algotrade.market.repository.RiskProfileRepository;
import com.algotrade.market.repository.TradingSettingsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final FilterConfigRepository filterConfigRepository;
    private final TradingSettingsRepository tradingSettingsRepository;
    private final RiskProfileRepository riskProfileRepository;

    @Override
    public void run(String... args) {
        seedFilters();
        seedTradingSettings();
        seedDefaultRiskProfile();
    }

    private void seedFilters() {
        List<String> names = List.of("VOLUME_GATE", "PRICE_ACTION", "VETO", "VWAP_EMA", "FVG", "POSITION_GATE");
        for (String name : names) {
            if (filterConfigRepository.findByFilterName(name).isEmpty()) {
                FilterConfig config = FilterConfig.builder()
                        .filterName(name)
                        .enabled(true)
                        .paramsJson("{}")
                        .updatedAt(LocalDateTime.now())
                        .build();
                filterConfigRepository.save(config);
            }
        }
        log.info("Filter configs seeded");
    }

    private void seedTradingSettings() {
        if (tradingSettingsRepository.count() == 0) {
            tradingSettingsRepository.save(TradingSettings.builder()
                    .mode(TradingSettings.TradingMode.DEMO)
                    .build());
            log.info("Trading settings seeded with DEMO mode");
        }
    }

    private void seedDefaultRiskProfile() {
        if (riskProfileRepository.count() == 0) {
            riskProfileRepository.save(RiskProfile.builder()
                    .name("Default")
                    .side("BOTH")
                    .riskAmount(200.0)
                    .atrMultiplier(1.0)
                    .target1Multiplier(1.0)
                    .target2Multiplier(1.8)
                    .target3Multiplier(2.8)
                    .trailStopLoss(100.0)
                    .isDefault(true)
                    .isActive(true)
                    .createdAt(LocalDateTime.now())
                    .build());
            log.info("Default risk profile seeded");
        }
    }
}