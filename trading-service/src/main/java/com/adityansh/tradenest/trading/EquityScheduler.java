package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.dto.QuoteDto;
import com.adityansh.tradenest.common.model.Fees;
import com.adityansh.tradenest.common.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Records every account's equity once a minute (only when it changed) to power the equity curve. */
@Component
public class EquityScheduler {

    private static final Logger log = LoggerFactory.getLogger(EquityScheduler.class);

    private final AccountRepository accounts;
    private final HoldingRepository holdings;
    private final EquityRepository equity;
    private final MarketData market;
    private final TradingService trading;
    private final Map<Long, Double> last = new ConcurrentHashMap<>();

    public EquityScheduler(AccountRepository accounts, HoldingRepository holdings, EquityRepository equity,
                           MarketData market, TradingService trading) {
        this.accounts = accounts;
        this.holdings = holdings;
        this.equity = equity;
        this.market = market;
        this.trading = trading;
    }

    @Scheduled(fixedDelayString = "${tradenest.trading.snapshot-ms:60000}", initialDelay = 30000)
    public void snapshotAll() {
        Map<String, QuoteDto> quotes;
        try {
            quotes = market.quotes();
        } catch (ApiException e) {
            log.warn("Skipping equity snapshot: {}", e.getMessage());
            return;
        }
        Map<Long, Double> held = new HashMap<>();
        for (Holding h : holdings.findAll()) {
            QuoteDto q = quotes.get(h.getSymbol());
            held.merge(h.getUserId(), h.getQuantity() * (q == null ? h.getAveragePrice() : q.price()), Double::sum);
        }
        for (Account a : accounts.findAll()) {
            double eq = Fees.round2(a.getCash() + held.getOrDefault(a.getUserId(), 0.0));
            Double prev = last.get(a.getUserId());
            if (prev == null || Math.abs(prev - eq) > 0.004) {
                trading.save(a, eq);
                last.put(a.getUserId(), eq);
            }
        }
    }

    @Scheduled(fixedDelay = 3600000, initialDelay = 600000)
    @Transactional
    public void prune() {
        int n = equity.deleteOlderThan(Instant.now().minus(Duration.ofDays(14)));
        if (n > 0) {
            log.info("Pruned {} old equity snapshots", n);
        }
    }
}
