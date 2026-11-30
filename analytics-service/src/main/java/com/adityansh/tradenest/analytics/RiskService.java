package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.analytics.engine.PortfolioSnapshot;
import com.adityansh.tradenest.analytics.engine.RiskEngine;
import com.adityansh.tradenest.analytics.engine.RiskReport;
import com.adityansh.tradenest.analytics.engine.StressTester;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class RiskService {

    private final DataGateway data;

    public RiskService(DataGateway data) {
        this.data = data;
    }

    public RiskReport risk(Long userId, int horizonDays, int paths) {
        PortfolioSnapshot s = data.snapshot(userId, data.quotes());
        return RiskEngine.analyze(s, paths, horizonDays, ThreadLocalRandom.current().nextLong());
    }

    public List<StressTester.StressResult> stress(Long userId) {
        PortfolioSnapshot s = data.snapshot(userId, data.quotes());
        return StressTester.presets().stream()
                .map(sc -> StressTester.run(s, sc))
                .sorted(Comparator.comparingDouble(StressTester.StressResult::pnl))
                .toList();
    }
}
