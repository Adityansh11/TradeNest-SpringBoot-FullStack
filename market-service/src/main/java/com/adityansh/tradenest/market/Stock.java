package com.adityansh.tradenest.market;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String symbol;

    private String company;
    private double price;
    private double changePercent;
    private String sector;

    public Stock() {
    }

    public Stock(String symbol, String company, double price, String sector) {
        this.symbol = symbol;
        this.company = company;
        this.price = price;
        this.sector = sector;
    }
}
