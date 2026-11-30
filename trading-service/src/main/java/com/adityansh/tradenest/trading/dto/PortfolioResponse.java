package com.adityansh.tradenest.trading.dto;

import java.util.List;

public record PortfolioResponse(double cashBalance, double investedValue, double currentValue,
                                double unrealizedPnl, double totalEquity, List<HoldingResponse> holdings) {
}
