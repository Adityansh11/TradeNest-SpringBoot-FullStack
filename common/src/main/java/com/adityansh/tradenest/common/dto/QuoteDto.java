package com.adityansh.tradenest.common.dto;

/** Market-service view of a stock, also used for service-to-service quote lookups. */
public record QuoteDto(String symbol, String company, String sector, double price,
                       double changePercent, double annualVol, double beta) {
}
