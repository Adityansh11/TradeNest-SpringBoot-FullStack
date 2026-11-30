package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.analytics.engine.PortfolioSnapshot;
import com.adityansh.tradenest.analytics.engine.Position;
import com.adityansh.tradenest.common.model.Fees;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Quick dashboard summary: sector concentration (HHI-style score), cash share, best and worst holding. */
@Service
public class InsightsService {

    private final DataGateway data;

    public InsightsService(DataGateway data) {
        this.data = data;
    }

    public Map<String, Object> insights(Long userId) {
        PortfolioSnapshot s = data.snapshot(userId, data.quotes());
        double invested = s.positionsValue();
        double total = s.totalValue();

        Map<String, Double> sectors = new LinkedHashMap<>();
        Position best = null;
        Position worst = null;
        for (Position p : s.positions()) {
            sectors.merge(p.sector(), p.value(), Double::sum);
            if (best == null || p.pnl() > best.pnl()) best = p;
            if (worst == null || p.pnl() < worst.pnl()) worst = p;
        }

        double hhi = 0;
        List<Map<String, Object>> allocation = new ArrayList<>();
        String topSector = "";
        double topPct = 0;
        for (Map.Entry<String, Double> e : sectors.entrySet()) {
            double w = invested == 0 ? 0 : e.getValue() / invested;
            hhi += w * w;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sector", e.getKey());
            row.put("percentage", Fees.round2(w * 100));
            allocation.add(row);
            if (w * 100 > topPct) {
                topPct = w * 100;
                topSector = e.getKey();
            }
        }
        allocation.sort((a, b) -> Double.compare(((Number) b.get("percentage")).doubleValue(), ((Number) a.get("percentage")).doubleValue()));

        double score = invested == 0 ? 0 : Math.max(0, Math.min(100, (1 - hhi) * 100));
        String message;
        if (invested == 0) {
            message = "Build your portfolio to receive diversification insights.";
        } else if (topPct >= 50) {
            message = "High concentration: " + topSector + " represents " + Math.round(topPct) + "% of your portfolio.";
        } else if (topPct >= 35) {
            message = "Moderate concentration: " + topSector + " represents " + Math.round(topPct) + "% of your portfolio.";
        } else {
            message = "Your portfolio has a relatively balanced sector allocation.";
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("diversificationScore", Fees.round2(score));
        out.put("cashPercentage", total == 0 ? 0 : Fees.round2(s.cash() / total * 100));
        out.put("portfolioValue", Fees.round2(invested));
        out.put("totalCapital", Fees.round2(total));
        out.put("sectorAllocation", allocation);
        out.put("bestHolding", best == null ? null : holding(best));
        out.put("worstHolding", worst == null ? null : holding(worst));
        out.put("riskMessage", message);
        return out;
    }

    private Map<String, Object> holding(Position p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("symbol", p.symbol());
        m.put("sector", p.sector());
        m.put("pnl", Fees.round2(p.pnl()));
        return m;
    }
}
