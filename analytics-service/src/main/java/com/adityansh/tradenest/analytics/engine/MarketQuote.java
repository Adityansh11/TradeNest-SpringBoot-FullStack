package com.adityansh.tradenest.analytics.engine;

public record MarketQuote(String symbol, String sector, double price, double annualVol, double beta) {
}
