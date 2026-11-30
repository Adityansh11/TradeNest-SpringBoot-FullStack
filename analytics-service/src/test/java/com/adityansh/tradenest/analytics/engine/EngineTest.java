package com.adityansh.tradenest.analytics.engine;

import com.adityansh.tradenest.common.model.Fees;
import com.adityansh.tradenest.common.model.StockProfile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EngineTest {

    private static Position pos(String sym, String sector, int qty, double price) {
        StockProfile p = StockProfile.of(sym);
        return new Position(sym, sector, qty, price, price, p.annualVol(), p.beta());
    }

    private static PortfolioSnapshot sample() {
        return new PortfolioSnapshot(13000, new ArrayList<>(List.of(
                pos("RELIANCE", "Energy", 8, 2940.2), pos("TCS", "IT", 4, 4125.6),
                pos("HDFCBANK", "Banking", 12, 1742.1), pos("SUNPHARMA", "Pharma", 6, 1682.35),
                pos("ITC", "FMCG", 30, 521.4))));
    }

    @Test
    void riskSharesSumToOneHundredPercent() {
        RiskReport r = RiskEngine.analyze(sample(), 1000, 21, 1L);
        double sum = r.contributions().stream().mapToDouble(RiskReport.RiskContribution::riskSharePct).sum();
        assertEquals(100.0, sum, 0.5);
        assertTrue(r.var99() > r.var95());
        assertTrue(r.es95() > r.var95());
    }

    @Test
    void diversificationLowersVolatilityBelowWeightedAverage() {
        RiskReport r = RiskEngine.analyze(sample(), 1000, 21, 1L);
        assertTrue(r.diversificationRatio() > 1.0);
    }

    @Test
    void monteCarloOneDayLossMatchesParametricVar() {
        RiskReport r = RiskEngine.analyze(sample(), 5000, 1, 7L);
        double mcLoss = r.monteCarlo().startValue() - r.monteCarlo().p5();
        assertEquals(r.var95(), mcLoss, r.var95() * 0.3);
    }

    @Test
    void emptyPortfolioIsHandled() {
        RiskReport r = RiskEngine.analyze(new PortfolioSnapshot(100000, List.of()), 500, 21, 1L);
        assertEquals("No positions", r.riskLevel());
        assertNull(r.monteCarlo());
    }

    @Test
    void sameSeedGivesSameResult() {
        assertEquals(RiskEngine.analyze(sample(), 800, 10, 99L).monteCarlo().p50(),
                RiskEngine.analyze(sample(), 800, 10, 99L).monteCarlo().p50());
    }

    @Test
    void crashHurtsHighBetaMoreThanDefensives() {
        PortfolioSnapshot risky = new PortfolioSnapshot(0, List.of(pos("TATAMOTORS", "Automobile", 100, 800)));
        PortfolioSnapshot calm = new PortfolioSnapshot(0, List.of(pos("HINDUNILVR", "FMCG", 33, 2400)));
        StressTester.Scenario crash = StressTester.presets().get(0);
        assertTrue(StressTester.run(risky, crash).pnlPct() < StressTester.run(calm, crash).pnlPct());
    }

    @Test
    void whatIfAppliesTradesAndReportsIssues() {
        var quotes = new java.util.HashMap<String, MarketQuote>();
        quotes.put("INFY", new MarketQuote("INFY", "IT", 1800, 0.24, 0.9));
        quotes.put("TCS", new MarketQuote("TCS", "IT", 4125.6, 0.21, 0.8));
        var applied = WhatIfEngine.apply(sample(), List.of(
                new WhatIfEngine.Leg("RELIANCE", WhatIfEngine.Side.SELL, 8),
                new WhatIfEngine.Leg("INFY", WhatIfEngine.Side.BUY, 5),
                new WhatIfEngine.Leg("TCS", WhatIfEngine.Side.SELL, 99)), quotes::get);
        assertFalse(applied.feasible());
        assertEquals(2, applied.issues().size()); // RELIANCE has no quote, TCS oversell
        assertTrue(applied.after().positions().stream().anyMatch(p -> p.symbol().equals("TCS")));
    }

    @Test
    void whatIfBuyFundedBySaleWorks() {
        var quotes = new java.util.HashMap<String, MarketQuote>();
        quotes.put("TCS", new MarketQuote("TCS", "IT", 4125.6, 0.21, 0.8));
        quotes.put("INFY", new MarketQuote("INFY", "IT", 1800, 0.24, 0.9));
        var applied = WhatIfEngine.apply(sample(), List.of(
                new WhatIfEngine.Leg("TCS", WhatIfEngine.Side.SELL, 4),
                new WhatIfEngine.Leg("INFY", WhatIfEngine.Side.BUY, 9)), quotes::get);
        assertTrue(applied.feasible());
        assertTrue(applied.after().positions().stream().noneMatch(p -> p.symbol().equals("TCS")));
    }

    @Test
    void brokerageIsCappedAtTwentyRupees() {
        assertEquals(20.0, Fees.brokerage(1_000_000));
        assertEquals(3.0, Fees.brokerage(10_000));
    }
}
