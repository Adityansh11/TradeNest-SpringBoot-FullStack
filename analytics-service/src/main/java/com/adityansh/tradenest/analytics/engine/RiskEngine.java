package com.adityansh.tradenest.analytics.engine;

import com.adityansh.tradenest.analytics.engine.RiskReport.MonteCarlo;
import com.adityansh.tradenest.analytics.engine.RiskReport.RiskContribution;
import com.adityansh.tradenest.analytics.engine.RiskReport.SectorWeight;

import com.adityansh.tradenest.common.model.FactorModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Parametric (variance-covariance) risk analysis plus a correlated Monte Carlo
 * simulation. Pure Java, no framework dependencies.
 */
public final class RiskEngine {

    private static final double Z95 = 1.6449;
    private static final double Z99 = 2.3263;
    /** phi(1.6449) / 0.05 : expected-shortfall multiplier at 95% for a normal distribution. */
    private static final double ES95_MULT = 2.0627;
    private static final double RISK_FREE = 0.06;
    private static final double MARKET_PREMIUM = 0.06;

    private RiskEngine() {
    }

    public static RiskReport analyze(PortfolioSnapshot s, int paths, int horizonDays, long seed) {
        paths = Math.max(200, Math.min(5000, paths));
        horizonDays = Math.max(1, Math.min(126, horizonDays));

        List<Position> ps = s.positions();
        int n = ps.size();
        double total = s.totalValue();
        double invested = s.positionsValue();

        if (n == 0 || total <= 0 || invested <= 0) {
            return empty(s);
        }

        double[] w = new double[n];
        double[] sig = new double[n];
        for (int i = 0; i < n; i++) {
            w[i] = ps.get(i).value() / total;
            sig[i] = ps.get(i).annualVol();
        }

        double[][] rho = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                rho[i][j] = correlation(ps.get(i), ps.get(j));
            }
        }

        double[] cw = new double[n]; // (Cov * w)_i
        double variance = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                cw[i] += rho[i][j] * sig[i] * sig[j] * w[j];
            }
            variance += w[i] * cw[i];
        }
        double sigmaP = Math.sqrt(Math.max(variance, 1e-12));
        double sigmaDaily = sigmaP / Math.sqrt(FactorModel.TRADING_DAYS);

        double beta = 0;
        double weightedVol = 0;
        for (int i = 0; i < n; i++) {
            beta += w[i] * ps.get(i).beta();
            weightedVol += w[i] * sig[i];
        }

        double var95 = Z95 * sigmaDaily * total;
        double var99 = Z99 * sigmaDaily * total;
        double es95 = ES95_MULT * sigmaDaily * total;

        // risk contributions
        List<RiskContribution> contributions = new ArrayList<>();
        double hhiRisk = 0;
        for (int i = 0; i < n; i++) {
            double share = w[i] * cw[i] / Math.max(variance, 1e-12);
            hhiRisk += share * share;
            Position p = ps.get(i);
            contributions.add(new RiskContribution(p.symbol(), p.sector(), r2(w[i] * 100), r2(sig[i] * 100), r2(share * 100)));
        }
        contributions.sort(Comparator.comparingDouble(RiskContribution::riskSharePct).reversed());
        double effectiveBets = hhiRisk > 0 ? 1.0 / hhiRisk : 0;

        // sector weights (of invested capital)
        Map<String, Double> sectorValue = new LinkedHashMap<>();
        double topPosition = 0;
        String topSymbol = "";
        for (Position p : ps) {
            sectorValue.merge(p.sector() == null ? "Other" : p.sector(), p.value(), Double::sum);
            if (p.value() > topPosition) {
                topPosition = p.value();
                topSymbol = p.symbol();
            }
        }
        double hhiSector = 0;
        List<SectorWeight> sectors = new ArrayList<>();
        String topSector = "";
        double topSectorPct = 0;
        for (Map.Entry<String, Double> e : sectorValue.entrySet()) {
            double wt = e.getValue() / invested;
            hhiSector += wt * wt;
            sectors.add(new SectorWeight(e.getKey(), r2(wt * 100)));
            if (wt * 100 > topSectorPct) {
                topSectorPct = wt * 100;
                topSector = e.getKey();
            }
        }
        sectors.sort(Comparator.comparingDouble(SectorWeight::weightPct).reversed());
        double sectorScore = Math.max(0, Math.min(100, (1 - hhiSector) * 100));
        double topWeightInvested = topPosition / invested;

        int riskScore = (int) Math.round(Math.max(0, Math.min(100,
                60.0 * Math.min(1.0, sigmaP / 0.35) + 20.0 * topWeightInvested + 20.0 * hhiSector)));
        String level = riskScore < 25 ? "Low" : riskScore < 50 ? "Moderate" : riskScore < 75 ? "High" : "Very high";

        // warnings
        List<String> warnings = new ArrayList<>();
        if (n < 3) {
            warnings.add("Only " + n + " position" + (n == 1 ? "" : "s") + ": stock-specific risk dominates your portfolio.");
        }
        if (topWeightInvested > 0.35 && n > 1) {
            warnings.add(topSymbol + " is " + Math.round(topWeightInvested * 100) + "% of your invested capital.");
        }
        if (topSectorPct > 50 && sectorValue.size() > 1) {
            warnings.add(topSector + " is " + Math.round(topSectorPct) + "% of your holdings.");
        }
        if (!contributions.isEmpty() && contributions.get(0).riskSharePct() > 40 && n > 1) {
            warnings.add(contributions.get(0).symbol() + " drives " + Math.round(contributions.get(0).riskSharePct())
                    + "% of total portfolio risk.");
        }
        if (beta > 1.2) {
            warnings.add("High market sensitivity (beta " + r2(beta) + "): the portfolio amplifies market moves.");
        }
        if (s.cash() / total < 0.05) {
            warnings.add("Low cash buffer (" + Math.round(s.cash() / total * 100) + "% of capital).");
        }

        MonteCarlo mc = monteCarlo(s, paths, horizonDays, seed);

        return new RiskReport(
                r2(invested), r2(s.cash()), r2(total),
                r2(sigmaP * 100), r2(sigmaDaily * 100), r2(beta),
                r2(var95), r2(var95 / total * 100),
                r2(var99), r2(var99 / total * 100),
                r2(es95), r2(es95 / total * 100),
                r2(weightedVol / sigmaP), r2(effectiveBets), r2(sectorScore),
                riskScore, level, contributions, sectors, warnings, mc);
    }

    private static MonteCarlo monteCarlo(PortfolioSnapshot s, int paths, int horizon, long seed) {
        List<Position> ps = s.positions();
        int n = ps.size();
        double start = s.totalValue();
        Random rnd = new Random(seed);
        double dt = 1.0 / FactorModel.TRADING_DAYS;
        double sqdt = Math.sqrt(dt);

        Map<String, Integer> sectorIndex = new LinkedHashMap<>();
        int[] sIdx = new int[n];
        double[] a = new double[n];
        double[] c = new double[n];
        double[] drift = new double[n];
        double[] vol = new double[n];
        double[] value = new double[n];
        for (int i = 0; i < n; i++) {
            Position p = ps.get(i);
            sIdx[i] = sectorIndex.computeIfAbsent(p.sector() == null ? "Other" : p.sector(), k -> sectorIndex.size());
            a[i] = FactorModel.marketLoading(p.beta());
            c[i] = FactorModel.idioLoading(p.beta());
            vol[i] = p.annualVol();
            double mu = RISK_FREE + MARKET_PREMIUM * p.beta();
            drift[i] = (mu - 0.5 * vol[i] * vol[i]) * dt;
            value[i] = p.value();
        }
        int sectorCount = sectorIndex.size();

        double[][] byDay = new double[horizon + 1][paths];
        double[] logR = new double[n];
        double[] zs = new double[sectorCount];
        double endSum = 0;
        int losses = 0;
        int bigLosses = 0;

        for (int p = 0; p < paths; p++) {
            Arrays.fill(logR, 0);
            byDay[0][p] = start;
            double end = start;
            for (int d = 1; d <= horizon; d++) {
                double zm = rnd.nextGaussian();
                for (int k = 0; k < sectorCount; k++) {
                    zs[k] = rnd.nextGaussian();
                }
                double v = s.cash();
                for (int i = 0; i < n; i++) {
                    double shock = a[i] * zm + FactorModel.SECTOR_LOADING * zs[sIdx[i]] + c[i] * rnd.nextGaussian();
                    logR[i] += drift[i] + vol[i] * sqdt * shock;
                    v += value[i] * Math.exp(logR[i]);
                }
                byDay[d][p] = v;
                end = v;
            }
            endSum += end;
            if (end < start) {
                losses++;
            }
            if (end < 0.9 * start) {
                bigLosses++;
            }
        }

        double[][] fan = new double[horizon + 1][5];
        for (int d = 0; d <= horizon; d++) {
            double[] col = byDay[d];
            Arrays.sort(col);
            fan[d][0] = r2(pct(col, 0.05));
            fan[d][1] = r2(pct(col, 0.25));
            fan[d][2] = r2(pct(col, 0.50));
            fan[d][3] = r2(pct(col, 0.75));
            fan[d][4] = r2(pct(col, 0.95));
        }
        double[] last = fan[horizon];
        return new MonteCarlo(horizon, paths, r2(start), r2(endSum / paths),
                last[0], last[1], last[2], last[3], last[4],
                r2(100.0 * losses / paths), r2(100.0 * bigLosses / paths), fan);
    }

    /** Same correlation structure the market engine generates: market factor + shared sector factor. */
    static double correlation(Position x, Position y) {
        if (x.symbol().equals(y.symbol())) {
            return 1.0;
        }
        double rho = FactorModel.marketLoading(x.beta()) * FactorModel.marketLoading(y.beta());
        if (x.sector() != null && x.sector().equals(y.sector())) {
            rho += FactorModel.SECTOR_LOADING * FactorModel.SECTOR_LOADING;
        }
        return rho;
    }

    private static double pct(double[] sorted, double q) {
        int idx = (int) Math.min(sorted.length - 1, Math.max(0, Math.round(q * (sorted.length - 1))));
        return sorted[idx];
    }

    private static RiskReport empty(PortfolioSnapshot s) {
        return new RiskReport(0, r2(s.cash()), r2(s.totalValue()), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                "No positions", List.of(), List.of(),
                List.of("Buy a few stocks to unlock risk analytics."), null);
    }

    private static double r2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
