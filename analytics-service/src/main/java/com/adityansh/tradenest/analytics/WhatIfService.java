package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.analytics.dto.WhatIfRequest;
import com.adityansh.tradenest.analytics.dto.WhatIfResponse;
import com.adityansh.tradenest.analytics.dto.WhatIfResponse.PresetCompare;
import com.adityansh.tradenest.analytics.engine.MarketQuote;
import com.adityansh.tradenest.analytics.engine.PortfolioSnapshot;
import com.adityansh.tradenest.analytics.engine.RiskEngine;
import com.adityansh.tradenest.analytics.engine.RiskReport;
import com.adityansh.tradenest.analytics.engine.StressTester;
import com.adityansh.tradenest.analytics.engine.WhatIfEngine;
import com.adityansh.tradenest.common.dto.QuoteDto;
import com.adityansh.tradenest.common.web.ApiException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * "What if I did this?" - applies hypothetical trades and/or market shocks to a COPY of the user's
 * portfolio and compares risk before and after. Nothing is ever executed or stored.
 */
@Service
public class WhatIfService {

    private final DataGateway data;

    public WhatIfService(DataGateway data) {
        this.data = data;
    }

    public WhatIfResponse run(Long userId, WhatIfRequest req) {
        Map<String, QuoteDto> quotes = data.quotes();
        PortfolioSnapshot base = data.snapshot(userId, quotes);

        List<WhatIfEngine.Leg> legs = new ArrayList<>();
        if (req.trades() != null) {
            for (WhatIfRequest.LegRequest l : req.trades()) {
                legs.add(new WhatIfEngine.Leg(l.symbol().trim().toUpperCase(Locale.ROOT),
                        WhatIfEngine.Side.valueOf(l.side().toUpperCase(Locale.ROOT)), l.quantity()));
            }
        }

        Map<String, Double> sectorShocks = new HashMap<>();
        if (req.sectorShockPct() != null) {
            for (Map.Entry<String, Double> e : req.sectorShockPct().entrySet()) {
                if (e.getValue() == null || e.getValue() < -60 || e.getValue() > 60) {
                    throw ApiException.badRequest("Sector shocks must be between -60% and +60%.");
                }
                sectorShocks.put(e.getKey(), e.getValue());
            }
        }
        boolean hasScenario = (req.marketShockPct() != null && req.marketShockPct() != 0) || !sectorShocks.isEmpty();
        if (legs.isEmpty() && !hasScenario) {
            throw ApiException.badRequest("Add at least one hypothetical trade or a market scenario.");
        }

        WhatIfEngine.Applied applied = WhatIfEngine.apply(base, legs, sym -> data.toQuote(quotes.get(sym)));
        PortfolioSnapshot after = applied.after();

        int horizon = req.horizonDays() == null ? 21 : req.horizonDays();
        long seed = ThreadLocalRandom.current().nextLong(); // same seed for both runs = fair comparison
        RiskReport rb = RiskEngine.analyze(base, 2500, horizon, seed);
        RiskReport ra = RiskEngine.analyze(after, 2500, horizon, seed);

        StressTester.StressResult sb = null;
        StressTester.StressResult sa = null;
        if (hasScenario) {
            StressTester.Scenario sc = new StressTester.Scenario("Your scenario", "Custom shocks you entered",
                    req.marketShockPct() == null ? 0 : req.marketShockPct(), sectorShocks);
            sb = StressTester.run(base, sc);
            sa = StressTester.run(after, sc);
        }

        List<PresetCompare> presets = new ArrayList<>();
        for (StressTester.Scenario sc : StressTester.presets()) {
            StressTester.StressResult x = StressTester.run(base, sc);
            StressTester.StressResult y = StressTester.run(after, sc);
            presets.add(new PresetCompare(sc.name(), sc.description(), x.pnl(), y.pnl(), x.pnlPct(), y.pnlPct()));
        }

        return new WhatIfResponse(applied.feasible(), applied.issues(), applied.legs(), applied.totalFees(),
                rb, ra, sb, sa, presets, insights(rb, ra, applied, presets));
    }

    private List<String> insights(RiskReport b, RiskReport a, WhatIfEngine.Applied applied, List<PresetCompare> presets) {
        List<String> out = new ArrayList<>();
        boolean anyApplied = applied.legs().stream().anyMatch(WhatIfEngine.LegResult::applied);
        if (!anyApplied) {
            out.add("None of the hypothetical trades could be applied, so the portfolio is unchanged.");
            return out;
        }
        if (b.totalCapital() > 0 && b.var95() == 0 && a.var95() > 0) {
            out.add("This would create your first positions: 1-day 95% VaR becomes " + money(a.var95()) + ".");
        } else if (b.var95() > 0) {
            double change = (a.var95() - b.var95()) / b.var95() * 100;
            if (change <= -5) {
                out.add("Lowers 1-day 95% VaR by " + Math.round(-change) + "% (" + money(b.var95()) + " to " + money(a.var95()) + ").");
            } else if (change >= 5) {
                out.add("Raises 1-day 95% VaR by " + Math.round(change) + "% (" + money(b.var95()) + " to " + money(a.var95()) + ").");
            } else {
                out.add("1-day VaR barely changes (" + money(b.var95()) + " to " + money(a.var95()) + ").");
            }
        }
        if (a.riskScore() != b.riskScore()) {
            out.add("Risk score moves from " + b.riskScore() + " (" + b.riskLevel() + ") to " + a.riskScore() + " (" + a.riskLevel() + ").");
        }
        double ds = a.sectorDiversificationScore() - b.sectorDiversificationScore();
        if (Math.abs(ds) >= 3) {
            out.add((ds > 0 ? "Improves" : "Reduces") + " sector diversification by " + Math.round(Math.abs(ds)) + " points.");
        }
        double db = a.beta() - b.beta();
        if (Math.abs(db) >= 0.05) {
            out.add("Market sensitivity (beta) goes from " + b.beta() + " to " + a.beta() + (db > 0 ? ": more exposed to market swings." : ": more defensive."));
        }
        if (!a.contributions().isEmpty() && a.contributions().get(0).riskSharePct() > 40 && a.contributions().size() > 1) {
            out.add(a.contributions().get(0).symbol() + " would drive " + Math.round(a.contributions().get(0).riskSharePct()) + "% of total risk.");
        }
        PresetCompare worst = presets.stream().min((x, y) -> Double.compare(x.afterPnl(), y.afterPnl())).orElse(null);
        if (worst != null && worst.afterPnl() < 0) {
            out.add("Worst preset stress: " + worst.name() + " would cost about " + money(-worst.afterPnl()) + " (was " + money(-Math.min(0, worst.beforePnl())) + " in that scenario before).");
        }
        if (applied.totalFees() > 0) {
            out.add("Brokerage for these trades: " + money(applied.totalFees()) + ".");
        }
        if (!applied.feasible()) {
            out.add("Some trades were skipped (see issues above); results reflect only the trades that could be applied.");
        }
        return out;
    }

    private static String money(double v) {
        return "Rs " + String.format("%,.0f", v);
    }
}
