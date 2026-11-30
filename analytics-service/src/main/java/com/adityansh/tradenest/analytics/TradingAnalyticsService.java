package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.analytics.TradingAnalytics.SymbolStat;
import com.adityansh.tradenest.analytics.TradingAnalytics.TradeStat;
import com.adityansh.tradenest.analytics.engine.PortfolioSnapshot;
import com.adityansh.tradenest.analytics.engine.Position;
import com.adityansh.tradenest.common.dto.EquityPoint;
import com.adityansh.tradenest.common.dto.InternalOrder;
import com.adityansh.tradenest.common.dto.QuoteDto;
import com.adityansh.tradenest.common.model.Fees;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TradingAnalyticsService {

    private static final int MAX_POINTS = 300;

    private final DataGateway data;

    public TradingAnalyticsService(DataGateway data) {
        this.data = data;
    }

    public TradingAnalytics compute(Long userId, int days) {
        Map<String, QuoteDto> quotes = data.quotes();
        PortfolioSnapshot snap = data.snapshot(userId, quotes);
        List<InternalOrder> orders = data.orders(userId);
        List<EquityPoint> curve = new ArrayList<>(data.equity(userId, days));

        double equity = snap.totalValue();
        double unrealized = 0;
        for (Position p : snap.positions()) {
            unrealized += p.pnl();
        }

        int buys = 0, sells = 0, wins = 0, losses = 0, closed = 0;
        double fees = 0, turnover = 0, realized = 0, grossWin = 0, grossLoss = 0;
        TradeStat best = null, worst = null;
        Map<String, double[]> perSymbol = new LinkedHashMap<>(); // trades, realized, volume

        for (InternalOrder o : orders) {
            double amount = o.quantity() * o.price();
            turnover += amount;
            fees += o.fee();
            double[] agg = perSymbol.computeIfAbsent(o.symbol(), k -> new double[3]);
            agg[0]++;
            agg[2] += amount;
            if ("BUY".equals(o.type())) {
                buys++;
                continue;
            }
            sells++;
            if (o.realizedPnl() == null) {
                continue;
            }
            double pnl = o.realizedPnl();
            closed++;
            realized += pnl;
            agg[1] += pnl;
            if (pnl > 0) {
                wins++;
                grossWin += pnl;
            } else if (pnl < 0) {
                losses++;
                grossLoss += -pnl;
            }
            if (best == null || pnl > best.pnl()) {
                best = new TradeStat(o.symbol(), Fees.round2(pnl), o.createdAt());
            }
            if (worst == null || pnl < worst.pnl()) {
                worst = new TradeStat(o.symbol(), Fees.round2(pnl), o.createdAt());
            }
        }

        double avgWin = wins == 0 ? 0 : grossWin / wins;
        double avgLoss = losses == 0 ? 0 : grossLoss / losses;
        Double profitFactor = grossLoss == 0 ? null : Fees.round2(grossWin / grossLoss);
        Double payoff = avgLoss == 0 ? null : Fees.round2(avgWin / avgLoss);
        double winRate = closed == 0 ? 0 : 100.0 * wins / closed;
        double expectancy = closed == 0 ? 0 : realized / closed;

        // equity curve + drawdown
        curve.add(new EquityPoint(Instant.now().toEpochMilli(), Fees.round2(equity)));
        curve = downsample(curve);
        double peak = 0, maxDd = 0;
        for (EquityPoint p : curve) {
            peak = Math.max(peak, p.equity());
            if (peak > 0) {
                maxDd = Math.max(maxDd, (peak - p.equity()) / peak * 100.0);
            }
        }
        double currentDd = peak > 0 ? (peak - equity) / peak * 100.0 : 0;

        List<SymbolStat> bySymbol = new ArrayList<>();
        for (Map.Entry<String, double[]> e : perSymbol.entrySet()) {
            QuoteDto q = quotes.get(e.getKey());
            bySymbol.add(new SymbolStat(e.getKey(), q == null ? "Other" : q.sector(), (int) e.getValue()[0],
                    Fees.round2(e.getValue()[1]), Fees.round2(e.getValue()[2])));
        }
        bySymbol.sort(Comparator.comparingDouble(SymbolStat::realizedPnl).reversed());

        List<String> insights = insights(orders.size(), buys, sells, closed, winRate, avgWin, avgLoss, fees, grossWin, realized, orders);

        double totalPnl = equity - Fees.STARTING_CASH;
        return new TradingAnalytics(Fees.STARTING_CASH, r(equity), r(snap.cash()), r(totalPnl),
                r(totalPnl / Fees.STARTING_CASH * 100), r(realized), r(unrealized), r(fees),
                orders.size(), buys, sells, r(turnover), closed, wins, losses, r(winRate), r(avgWin), r(avgLoss),
                profitFactor, r(expectancy), payoff, best, worst, r(maxDd), r(currentDd), r(peak),
                bySymbol, curve, insights);
    }

    private List<String> insights(int total, int buys, int sells, int closed, double winRate, double avgWin,
                                  double avgLoss, double fees, double grossWin, double realized, List<InternalOrder> orders) {
        List<String> out = new ArrayList<>();
        if (total == 0) {
            out.add("No trades yet. Your analytics will appear after your first order.");
            return out;
        }
        if (closed == 0) {
            out.add("You have " + buys + " buy order" + (buys == 1 ? "" : "s") + " but no completed sales yet. Win rate and payoff ratio appear after your first sell.");
        } else {
            if (closed >= 3 && winRate >= 50 && avgLoss > avgWin) {
                out.add("You win most trades, but your average loss (" + money(avgLoss) + ") is bigger than your average win (" + money(avgWin) + "). Consider exiting losers sooner or letting winners run.");
            }
            if (closed >= 3 && winRate < 40 && avgWin > avgLoss * 1.5) {
                out.add("Low win rate but large winners: a trend-following profile. Keep position sizes small enough to survive losing streaks.");
            }
            if (closed < 5) {
                out.add("Only " + closed + " closed trade" + (closed == 1 ? "" : "s") + " so far; treat win rate and expectancy as noisy until you have more.");
            }
        }
        if (fees > 0 && grossWin > 0 && fees / grossWin > 0.1) {
            out.add("Brokerage has consumed " + Math.round(fees / grossWin * 100) + "% of your gross winning trades. Fewer, larger trades cost less.");
        }
        Instant dayAgo = Instant.now().minus(Duration.ofHours(24));
        long recent = orders.stream().filter(o -> o.createdAt() != null && o.createdAt().isAfter(dayAgo)).count();
        if (recent > 20) {
            out.add("You placed " + recent + " orders in the last 24 hours. High trading frequency usually raises costs more than it raises returns.");
        }
        if (realized < 0 && closed >= 3) {
            out.add("Realized P&L is negative after fees. Review which symbols lost money in the table below.");
        }
        return out;
    }

    private List<EquityPoint> downsample(List<EquityPoint> in) {
        if (in.size() <= MAX_POINTS) {
            return in;
        }
        List<EquityPoint> out = new ArrayList<>();
        double step = (in.size() - 1) / (double) (MAX_POINTS - 1);
        for (int i = 0; i < MAX_POINTS; i++) {
            out.add(in.get((int) Math.round(i * step)));
        }
        return out;
    }

    private static double r(double v) {
        return Fees.round2(v);
    }

    private static String money(double v) {
        return "Rs " + String.format("%,.0f", v);
    }
}
