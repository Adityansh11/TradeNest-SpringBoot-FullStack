package com.adityansh.tradenest.common.model;

/**
 * One market factor + one sector factor + idiosyncratic noise:
 *   r_i = a_i * Z_market + b * Z_sector(i) + c_i * Z_i      with a^2 + b^2 + c^2 = 1
 */
public final class FactorModel {

    public static final double SECTOR_LOADING = 0.45;
    public static final double TRADING_DAYS = 252.0;

    private FactorModel() {
    }

    public static double marketLoading(double beta) {
        return Math.max(0.2, Math.min(0.7, 0.45 * beta));
    }

    public static double idioLoading(double beta) {
        double a = marketLoading(beta);
        return Math.sqrt(1.0 - a * a - SECTOR_LOADING * SECTOR_LOADING);
    }
}
