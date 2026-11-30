package com.adityansh.tradenest.analytics.engine;

public record Position(
        String symbol,
        String sector,
        int quantity,
        double avgPrice,
        double price,
        double annualVol,
        double beta
) {
    public double value() {
        return quantity * price;
    }

    public double cost() {
        return quantity * avgPrice;
    }

    public double pnl() {
        return value() - cost();
    }
}
