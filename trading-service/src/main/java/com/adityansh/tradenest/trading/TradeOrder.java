package com.adityansh.tradenest.trading;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "orders", indexes = @Index(name = "idx_orders_user", columnList = "user_id,created_at"))
@Getter
@Setter
public class TradeOrder {

    public enum Type { BUY, SELL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false, length = 10)
    private Type type;

    private int quantity;
    private double price;
    private double fee;

    /** Only set on SELL orders: (price - average cost) * quantity - fee. */
    private Double realizedPnl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
