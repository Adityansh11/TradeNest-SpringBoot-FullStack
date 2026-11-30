package com.adityansh.tradenest.trading.dto;

import java.time.Instant;

public record OrderResponse(Long id, String symbol, String company, String type, int quantity, double price,
                            double totalAmount, double fee, Double realizedPnl, Instant createdAt) {
}
