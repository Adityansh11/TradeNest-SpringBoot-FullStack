package com.adityansh.tradenest.analytics.engine;

import java.util.List;

public record RiskReport(
        double portfolioValue,
        double cash,
        double totalCapital,
        double annualVolPct,
        double dailyVolPct,
        double beta,
        double var95,
        double var95Pct,
        double var99,
        double var99Pct,
        double es95,
        double es95Pct,
        double diversificationRatio,
        double effectiveBets,
        double sectorDiversificationScore,
        int riskScore,
        String riskLevel,
        List<RiskContribution> contributions,
        List<SectorWeight> sectors,
        List<String> warnings,
        MonteCarlo monteCarlo
) {
    public record RiskContribution(String symbol, String sector, double weightPct, double volPct, double riskSharePct) {
    }

    public record SectorWeight(String sector, double weightPct) {
    }

    /** fan[d] = {p5, p25, p50, p75, p95} of portfolio value after d days (d = 0..horizonDays). */
    public record MonteCarlo(
            int horizonDays,
            int paths,
            double startValue,
            double expectedValue,
            double p5,
            double p25,
            double p50,
            double p75,
            double p95,
            double probLossPct,
            double probLoss10Pct,
            double[][] fan
    ) {
    }
}
