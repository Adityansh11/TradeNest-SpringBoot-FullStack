package com.adityansh.tradenest.trading;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "equity_snapshots", indexes = @Index(name = "idx_equity_user_ts", columnList = "user_id,ts"))
@Getter
@Setter
public class EquitySnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Instant ts;

    private double equity;
    private double cash;
}
