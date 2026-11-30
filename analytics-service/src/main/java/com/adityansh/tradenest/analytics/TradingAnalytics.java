package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.common.dto.EquityPoint;

import java.time.Instant;
import java.util.List;

public record TradingAnalytics(
        double startingCapital,
        double totalEquity,
        double cash,
        double totalPnl,
        double totalReturnPct,
        double realizedPnl,
        double unrealizedPnl,
        double feesPaid,
        int totalOrders,
        int buyOrders,
        int sellOrders,
        double turnover,
        int closedTrades,
        int wins,
        int losses,
        double winRatePct,
        double avgWin,
        double avgLoss,
        Double profitFactor,
        double expectancy,
        Double payoffRatio,
        TradeStat bestTrade,
        TradeStat worstTrade,
        double maxDrawdownPct,
        double currentDrawdownPct,
        double peakEquity,
        List<SymbolStat> bySymbol,
        List<EquityPoint> equityCurve,
        List<String> insights) {

    public record TradeStat(String symbol, double pnl, Instant at) {
    }

    public record SymbolStat(String symbol, String sector, int trades, double realizedPnl, double volume) {
    }
}
