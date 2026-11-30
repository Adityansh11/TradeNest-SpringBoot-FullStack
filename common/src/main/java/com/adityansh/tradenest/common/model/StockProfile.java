package com.adityansh.tradenest.common.model;

import java.util.Map;

/**
 * Static risk parameters per symbol, shared by the market engine (which generates prices from them)
 * and the analytics service (which assumes the same volatility/beta/correlation when measuring risk).
 */
public record StockProfile(double annualVol, double beta) {

    private static final StockProfile DEFAULT = new StockProfile(0.25, 1.0);

    private static final Map<String, StockProfile> PROFILES = Map.ofEntries(
            Map.entry("RELIANCE", new StockProfile(0.24, 1.05)),
            Map.entry("TCS", new StockProfile(0.21, 0.80)),
            Map.entry("INFY", new StockProfile(0.24, 0.90)),
            Map.entry("WIPRO", new StockProfile(0.26, 0.90)),
            Map.entry("HDFCBANK", new StockProfile(0.22, 1.00)),
            Map.entry("ICICIBANK", new StockProfile(0.25, 1.15)),
            Map.entry("KOTAKBANK", new StockProfile(0.24, 1.00)),
            Map.entry("SBIN", new StockProfile(0.30, 1.30)),
            Map.entry("BAJFINANCE", new StockProfile(0.30, 1.30)),
            Map.entry("ITC", new StockProfile(0.20, 0.70)),
            Map.entry("HINDUNILVR", new StockProfile(0.17, 0.50)),
            Map.entry("TATAMOTORS", new StockProfile(0.34, 1.40)),
            Map.entry("MARUTI", new StockProfile(0.26, 1.00)),
            Map.entry("SUNPHARMA", new StockProfile(0.22, 0.65)),
            Map.entry("DRREDDY", new StockProfile(0.23, 0.60)),
            Map.entry("LT", new StockProfile(0.25, 1.10)),
            Map.entry("ONGC", new StockProfile(0.28, 1.10)),
            Map.entry("BHARTIARTL", new StockProfile(0.24, 0.85))
    );

    public static StockProfile of(String symbol) {
        return PROFILES.getOrDefault(symbol == null ? "" : symbol.toUpperCase(), DEFAULT);
    }
}
