package com.adityansh.tradenest.market;

public record MarketEvent(long ts, String headline, String sector, double impactPct, String source) {
}
