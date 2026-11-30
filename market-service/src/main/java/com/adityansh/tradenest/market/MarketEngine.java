package com.adityansh.tradenest.market;

import com.adityansh.tradenest.common.model.FactorModel;
import com.adityansh.tradenest.common.model.Fees;
import com.adityansh.tradenest.common.model.StockProfile;
import com.adityansh.tradenest.common.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulated market: correlated geometric Brownian motion driven by the shared factor model
 * (market + sector + stock-specific noise), switching between regimes and emitting synthetic news.
 * Everything here is fictional; no real market data is used.
 */
@Service
public class MarketEngine {

    private static final Logger log = LoggerFactory.getLogger(MarketEngine.class);
    private static final int HISTORY = 600;

    public enum Regime {
        NORMAL(1.0, 0.0), BULL(0.9, 0.5), BEAR(1.4, -0.7), VOLATILE(1.9, 0.0);

        final double volMult;
        /** drift added per tick, in basis points, scaled by each stock's beta */
        final double biasBps;

        Regime(double volMult, double biasBps) {
            this.volMult = volMult;
            this.biasBps = biasBps;
        }
    }

    private static final String[] GOOD = {
            "%s stocks rally on strong demand outlook",
            "Analysts upgrade %s sector after upbeat earnings",
            "Policy tailwind lifts %s shares"};
    private static final String[] BAD = {
            "%s shares slide on regulatory concerns",
            "Profit-taking hits the %s sector",
            "Weak guidance weighs on %s stocks"};

    private final StockRepository stocks;
    private final boolean enabled;
    private final int tickMs;
    private final double simMinutes;
    private final double dt;
    private final Random rnd = new Random();

    private volatile Regime regime = Regime.NORMAL;
    private long tickCount;
    private LocalDate dayOpenDate = LocalDate.now();
    private final Map<String, Double> dayOpen = new HashMap<>();
    private final Map<String, Double> basePrice = new HashMap<>();
    private final Map<String, Deque<Tick>> history = new ConcurrentHashMap<>();
    private final Deque<Tick> indexHistory = new ArrayDeque<>();
    private final Deque<MarketEvent> events = new ArrayDeque<>();
    private volatile double indexLevel = 1000;
    private volatile double indexOpen = 1000;
    private volatile int advancers;
    private volatile int decliners;

    public MarketEngine(StockRepository stocks,
                        @Value("${tradenest.market.enabled:true}") boolean enabled,
                        @Value("${tradenest.market.tick-ms:3000}") int tickMs,
                        @Value("${tradenest.market.sim-minutes-per-tick:3}") double simMinutes) {
        this.stocks = stocks;
        this.enabled = enabled;
        this.tickMs = tickMs;
        this.simMinutes = simMinutes;
        // one trading day = 375 minutes, 252 trading days per year
        this.dt = simMinutes / (375.0 * FactorModel.TRADING_DAYS);
        for (Stock s : SeedData.stocks()) {
            basePrice.put(s.getSymbol(), s.getPrice());
        }
    }

    @Scheduled(fixedDelayString = "${tradenest.market.tick-ms:3000}", initialDelay = 4000)
    @Transactional
    public synchronized void tick() {
        if (!enabled) {
            return;
        }
        List<Stock> list = stocks.findAll();
        if (list.isEmpty()) {
            return;
        }
        resetDayIfNeeded(list);
        tickCount++;

        if (rnd.nextDouble() < 1.0 / 500) {
            rotateRegime();
        }
        if (rnd.nextDouble() < 1.0 / 220) {
            randomNews(list);
        }

        double zm = rnd.nextGaussian();
        Map<String, Double> sectorShock = new HashMap<>();
        Regime r = regime;
        for (Stock s : list) {
            StockProfile p = StockProfile.of(s.getSymbol());
            double a = FactorModel.marketLoading(p.beta());
            double c = FactorModel.idioLoading(p.beta());
            double zs = sectorShock.computeIfAbsent(String.valueOf(s.getSector()), k -> rnd.nextGaussian());
            double shock = a * zm + FactorModel.SECTOR_LOADING * zs + c * rnd.nextGaussian();
            double vol = p.annualVol() * r.volMult;
            double logRet = -0.5 * vol * vol * dt + vol * Math.sqrt(dt) * shock + (r.biasBps / 10000.0) * p.beta();
            s.setPrice(Math.max(1.0, Fees.round2(s.getPrice() * Math.exp(logRet))));
        }
        finishTick(list);
    }

    private void finishTick(List<Stock> list) {
        long now = System.currentTimeMillis();
        int up = 0;
        int down = 0;
        double idx = 0;
        for (Stock s : list) {
            double open = dayOpen.computeIfAbsent(s.getSymbol(), k -> s.getPrice());
            double chg = open == 0 ? 0 : (s.getPrice() - open) / open * 100.0;
            s.setChangePercent(Fees.round2(chg));
            if (chg > 0) up++;
            else if (chg < 0) down++;
            idx += s.getPrice() / basePrice.computeIfAbsent(s.getSymbol(), k -> s.getPrice());
            push(history.computeIfAbsent(s.getSymbol(), k -> new ArrayDeque<>()), new Tick(now, s.getPrice()));
        }
        stocks.saveAll(list);
        indexLevel = Fees.round2(1000.0 * idx / list.size());
        advancers = up;
        decliners = down;
        push(indexHistory, new Tick(now, indexLevel));
    }

    private void resetDayIfNeeded(List<Stock> list) {
        LocalDate today = LocalDate.now();
        if (dayOpen.isEmpty() || !today.equals(dayOpenDate)) {
            dayOpenDate = today;
            dayOpen.clear();
            double idx = 0;
            for (Stock s : list) {
                dayOpen.put(s.getSymbol(), s.getPrice());
                idx += s.getPrice() / basePrice.computeIfAbsent(s.getSymbol(), k -> s.getPrice());
            }
            indexOpen = Fees.round2(1000.0 * idx / list.size());
        }
    }

    private void rotateRegime() {
        double x = rnd.nextDouble();
        Regime next = x < 0.45 ? Regime.NORMAL : x < 0.70 ? Regime.BULL : x < 0.85 ? Regime.BEAR : Regime.VOLATILE;
        if (next != regime) {
            regime = next;
            log.info("Market regime -> {}", next);
        }
    }

    private void randomNews(List<Stock> list) {
        boolean positive = rnd.nextDouble() < (regime == Regime.BEAR ? 0.35 : regime == Regime.BULL ? 0.65 : 0.5);
        double magnitude = 0.6 + rnd.nextDouble() * 1.9;
        double impact = positive ? magnitude : -magnitude;
        if (rnd.nextDouble() < 0.15) {
            String headline = positive ? "RBI holds rates steady; markets cheer" : "Global selloff spooks Dalal Street";
            shock(list, null, impact, headline, "SIMULATED");
        } else {
            List<String> sectors = list.stream().map(Stock::getSector).distinct().toList();
            String sector = sectors.get(rnd.nextInt(sectors.size()));
            String[] templates = positive ? GOOD : BAD;
            shock(list, sector, impact, String.format(templates[rnd.nextInt(templates.length)], sector), "SIMULATED");
        }
    }

    /** Instant price jump (sector shocks are 1:1, market-wide shocks are scaled by beta). */
    private void shock(List<Stock> list, String sector, double pct, String headline, String source) {
        for (Stock s : list) {
            if (sector != null && !sector.equalsIgnoreCase(s.getSector())) {
                continue;
            }
            double mult = sector == null ? StockProfile.of(s.getSymbol()).beta() : 1.0;
            s.setPrice(Math.max(1.0, Fees.round2(s.getPrice() * (1 + pct / 100.0 * mult))));
        }
        synchronized (events) {
            events.addFirst(new MarketEvent(System.currentTimeMillis(), headline, sector, Fees.round2(pct), source));
            while (events.size() > 30) {
                events.removeLast();
            }
        }
    }

    // ---------- admin controls ----------

    @Transactional
    public synchronized MarketEvent injectEvent(String sector, double pct, String headline) {
        List<Stock> list = stocks.findAll();
        String resolved = null;
        if (sector != null && !sector.isBlank()) {
            resolved = list.stream().map(Stock::getSector).filter(x -> x != null && x.equalsIgnoreCase(sector.trim()))
                    .findFirst().orElseThrow(() -> ApiException.badRequest("Unknown sector: " + sector));
        }
        String title = headline == null || headline.isBlank()
                ? (resolved == null ? "Market-wide event" : resolved + " sector event") : headline.trim();
        resetDayIfNeeded(list);
        shock(list, resolved, pct, title, "ADMIN");
        finishTick(list);
        return events().get(0);
    }

    public synchronized void setRegime(Regime r) {
        this.regime = r;
    }

    // ---------- read side ----------

    public MarketStatus status() {
        double chg = indexOpen == 0 ? 0 : (indexLevel - indexOpen) / indexOpen * 100.0;
        return new MarketStatus(regime.name(), tickCount, indexLevel, Fees.round2(chg), advancers, decliners,
                tickMs, simMinutes, true, System.currentTimeMillis());
    }

    public List<Tick> history(String symbol, int limit) {
        Deque<Tick> q = history.get(symbol.toUpperCase());
        return q == null ? List.of() : tail(q, limit);
    }

    public List<Tick> indexHistory(int limit) {
        return tail(indexHistory, limit);
    }

    public List<MarketEvent> events() {
        synchronized (events) {
            return new ArrayList<>(events);
        }
    }

    private void push(Deque<Tick> q, Tick t) {
        synchronized (q) {
            q.addLast(t);
            while (q.size() > HISTORY) {
                q.pollFirst();
            }
        }
    }

    private List<Tick> tail(Deque<Tick> q, int limit) {
        synchronized (q) {
            List<Tick> all = new ArrayList<>(q);
            int from = Math.max(0, all.size() - Math.max(1, limit));
            return all.subList(from, all.size());
        }
    }
}
