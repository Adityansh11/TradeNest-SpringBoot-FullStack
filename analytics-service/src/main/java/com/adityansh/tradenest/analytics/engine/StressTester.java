package com.adityansh.tradenest.analytics.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Deterministic what-happens-if-the-market-moves scenarios. */
public final class StressTester {

    private StressTester() {
    }

    public record Scenario(String name, String description, double marketShockPct, Map<String, Double> sectorShockPct) {
    }

    public record PositionImpact(String symbol, double shockPct, double pnl) {
    }

    public record StressResult(
            String name,
            String description,
            double pnl,
            double pnlPct,
            double valueAfter,
            String worstSymbol,
            double worstPnl,
            List<PositionImpact> impacts
    ) {
    }

    public static List<Scenario> presets() {
        return List.of(
                new Scenario("Market crash", "Broad market falls 15%; high-beta stocks fall more.", -15, Map.of()),
                new Scenario("Mild correction", "Market slips 7%.", -7, Map.of()),
                new Scenario("Bull rally", "Market rises 10%.", 10, Map.of()),
                new Scenario("IT selloff", "IT stocks fall 20% on weak global demand.", 0, Map.of("IT", -20.0)),
                new Scenario("Banking stress", "Banks and lenders fall 15% with a mild market dip.", -3,
                        Map.of("Banking", -15.0, "Financials", -15.0)),
                new Scenario("Rate-hike shock", "Higher rates hurt autos, lenders and infrastructure.", 0,
                        Map.of("Automobile", -8.0, "Financials", -8.0, "Infrastructure", -6.0, "Banking", 2.0)),
                new Scenario("Oil spike", "Crude jumps: energy gains, consumers and autos suffer.", -2,
                        Map.of("Energy", 12.0, "Automobile", -6.0, "FMCG", -3.0)),
                new Scenario("Defensive rotation", "Money moves into defensives.", -5,
                        Map.of("FMCG", 4.0, "Pharma", 5.0))
        );
    }

    public static StressResult run(PortfolioSnapshot s, Scenario sc) {
        double total = s.totalValue();
        double pnl = 0;
        double worst = 0;
        String worstSymbol = "-";
        List<PositionImpact> impacts = new ArrayList<>();
        Map<String, Double> sectorShocks = sc.sectorShockPct() == null ? Map.of() : sc.sectorShockPct();

        for (Position p : s.positions()) {
            double shock = p.beta() * sc.marketShockPct()
                    + sectorShocks.getOrDefault(p.sector(), 0.0);
            shock = Math.max(-95.0, Math.min(200.0, shock));
            double delta = p.value() * shock / 100.0;
            pnl += delta;
            impacts.add(new PositionImpact(p.symbol(), r2(shock), r2(delta)));
            if (delta < worst) {
                worst = delta;
                worstSymbol = p.symbol();
            }
        }
        impacts.sort((x, y) -> Double.compare(x.pnl(), y.pnl()));
        return new StressResult(sc.name(), sc.description(), r2(pnl),
                total > 0 ? r2(pnl / total * 100) : 0, r2(total + pnl), worstSymbol, r2(worst), impacts);
    }

    private static double r2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
