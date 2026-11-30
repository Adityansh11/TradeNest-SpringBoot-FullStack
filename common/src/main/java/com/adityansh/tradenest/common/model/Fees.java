package com.adityansh.tradenest.common.model;

/** Zerodha-style brokerage: 0.03% of turnover capped at Rs 20 per order. Statutory charges are ignored. */
public final class Fees {

    public static final double STARTING_CASH = 100000.0;

    private Fees() {
    }

    public static double brokerage(double turnover) {
        return round2(Math.min(20.0, turnover * 0.0003));
    }

    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
