package com.adityansh.tradenest.market;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    /** Adds any seed stock that is missing, so upgrades pick up new symbols without touching existing prices. */
    @Bean
    CommandLineRunner seedStocks(StockRepository repo) {
        return args -> {
            for (Stock s : SeedData.stocks()) {
                if (repo.findBySymbol(s.getSymbol()).isEmpty()) {
                    repo.save(s);
                }
            }
        };
    }
}
