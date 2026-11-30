package com.adityansh.tradenest.trading.dto;

public record HoldingResponse(Long id, String symbol, String company, String sector, int quantity,
                              double averagePrice, double currentPrice, double value, double pnl,
                              double pnlPct, double dayChangePct) {
}
