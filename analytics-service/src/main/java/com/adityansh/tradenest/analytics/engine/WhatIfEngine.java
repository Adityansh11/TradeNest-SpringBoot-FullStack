package com.adityansh.tradenest.analytics.engine;

import com.adityansh.tradenest.common.model.Fees;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Applies hypothetical trades to a copy of a portfolio. Never touches real data. */
public final class WhatIfEngine {

    private WhatIfEngine() {
    }

    public enum Side { BUY, SELL }

    public record Leg(String symbol, Side side, int quantity) {
    }

    public record LegResult(String symbol, String side, int quantity, double price,
                            double amount, double fee, boolean applied, String note) {
    }

    public record Applied(PortfolioSnapshot after, List<LegResult> legs, List<String> issues,
                          double totalFees, boolean feasible) {
    }

    public static Applied apply(PortfolioSnapshot base, List<Leg> legs, Function<String, MarketQuote> quotes) {
        Map<String, Position> book = new LinkedHashMap<>();
        for (Position p : base.positions()) {
            book.put(p.symbol(), p);
        }
        double cash = base.cash();
        double fees = 0;
        List<LegResult> results = new ArrayList<>();
        List<String> issues = new ArrayList<>();

        for (Leg leg : legs) {
            String sym = leg.symbol() == null ? "" : leg.symbol().trim().toUpperCase();
            MarketQuote q = quotes.apply(sym);
            if (q == null) {
                issues.add("Unknown symbol " + sym + ".");
                results.add(new LegResult(sym, leg.side().name(), leg.quantity(), 0, 0, 0, false, "Unknown symbol"));
                continue;
            }
            double turnover = Fees.round2(q.price() * leg.quantity());
            double fee = Fees.brokerage(turnover);

            if (leg.side() == Side.BUY) {
                double cost = turnover + fee;
                if (cost > cash + 1e-9) {
                    issues.add("Not enough cash to buy " + leg.quantity() + " " + sym + " (needs "
                            + money(cost) + ", available " + money(cash) + ").");
                    results.add(new LegResult(sym, "BUY", leg.quantity(), q.price(), turnover, fee, false, "Insufficient cash"));
                    continue;
                }
                cash -= cost;
                Position cur = book.get(sym);
                if (cur == null) {
                    book.put(sym, new Position(sym, q.sector(), leg.quantity(), q.price(), q.price(), q.annualVol(), q.beta()));
                } else {
                    int newQty = cur.quantity() + leg.quantity();
                    double newAvg = (cur.avgPrice() * cur.quantity() + turnover) / newQty;
                    book.put(sym, new Position(sym, cur.sector(), newQty, newAvg, q.price(), cur.annualVol(), cur.beta()));
                }
                fees += fee;
                results.add(new LegResult(sym, "BUY", leg.quantity(), q.price(), turnover, fee, true, "OK"));
            } else {
                Position cur = book.get(sym);
                if (cur == null || cur.quantity() < leg.quantity()) {
                    int have = cur == null ? 0 : cur.quantity();
                    issues.add("Cannot sell " + leg.quantity() + " " + sym + " (you would hold " + have + ").");
                    results.add(new LegResult(sym, "SELL", leg.quantity(), q.price(), turnover, fee, false, "Not enough shares"));
                    continue;
                }
                cash += turnover - fee;
                int left = cur.quantity() - leg.quantity();
                if (left == 0) {
                    book.remove(sym);
                } else {
                    book.put(sym, new Position(sym, cur.sector(), left, cur.avgPrice(), q.price(), cur.annualVol(), cur.beta()));
                }
                fees += fee;
                results.add(new LegResult(sym, "SELL", leg.quantity(), q.price(), turnover, fee, true, "OK"));
            }
        }

        PortfolioSnapshot after = new PortfolioSnapshot(Fees.round2(cash), new ArrayList<>(book.values()));
        return new Applied(after, results, issues, Fees.round2(fees), issues.isEmpty());
    }

    private static String money(double v) {
        return "Rs " + String.format("%,.2f", v);
    }
}
