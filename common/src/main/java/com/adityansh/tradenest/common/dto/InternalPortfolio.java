package com.adityansh.tradenest.common.dto;

import java.util.List;

/** Trading-service raw account state (no prices), consumed by the analytics service. */
public record InternalPortfolio(Long userId, double cash, List<RawHolding> holdings) {

    public record RawHolding(String symbol, int quantity, double averagePrice) {
    }
}
