package com.adityansh.tradenest.market;

public record MarketStatus(String regime, long ticks, double indexLevel, double indexChangePct,
                           int advancers, int decliners, int tickMs, double simMinutesPerTick,
                           boolean simulated, long serverTime) {
}
