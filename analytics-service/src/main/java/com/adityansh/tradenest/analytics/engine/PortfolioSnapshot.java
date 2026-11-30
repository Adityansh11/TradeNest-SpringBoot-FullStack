package com.adityansh.tradenest.analytics.engine;

import java.util.List;

public record PortfolioSnapshot(double cash, List<Position> positions) {

    public double positionsValue() {
        double v = 0;
        for (Position p : positions) {
            v += p.value();
        }
        return v;
    }

    public double totalValue() {
        return cash + positionsValue();
    }
}
