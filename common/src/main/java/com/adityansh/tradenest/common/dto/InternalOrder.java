package com.adityansh.tradenest.common.dto;

import java.time.Instant;

public record InternalOrder(Long id, String symbol, String type, int quantity, double price,
                            double fee, Double realizedPnl, Instant createdAt) {
}
