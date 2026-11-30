package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.dto.EquityPoint;
import com.adityansh.tradenest.common.dto.InternalOrder;
import com.adityansh.tradenest.common.dto.InternalPortfolio;
import com.adityansh.tradenest.common.dto.QuoteDto;
import com.adityansh.tradenest.common.model.Fees;
import com.adityansh.tradenest.common.web.ApiException;
import com.adityansh.tradenest.trading.dto.HoldingResponse;
import com.adityansh.tradenest.trading.dto.OrderResponse;
import com.adityansh.tradenest.trading.dto.PortfolioResponse;
import com.adityansh.tradenest.trading.dto.TradeRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class TradingService {

    private static final Logger log = LoggerFactory.getLogger(TradingService.class);

    private final AccountBootstrap bootstrap;
    private final AccountRepository accounts;
    private final HoldingRepository holdings;
    private final OrderRepository orders;
    private final EquityRepository equity;
    private final MarketData market;
    private final TradeExecutor executor;

    public TradingService(AccountBootstrap bootstrap, AccountRepository accounts, HoldingRepository holdings,
                          OrderRepository orders, EquityRepository equity, MarketData market, TradeExecutor executor) {
        this.bootstrap = bootstrap;
        this.accounts = accounts;
        this.holdings = holdings;
        this.orders = orders;
        this.equity = equity;
        this.market = market;
        this.executor = executor;
    }

    public OrderResponse trade(Long userId, TradeRequest req, TradeOrder.Type type) {
        bootstrap.ensure(userId);
        QuoteDto quote = market.quote(req.symbol().trim().toUpperCase(Locale.ROOT));
        TradeOrder order = executor.execute(userId, quote, req.quantity(), type);
        try {
            snapshot(userId);
        } catch (RuntimeException e) {
            log.debug("Equity snapshot skipped: {}", e.getMessage());
        }
        return toResponse(order, quote.company());
    }

    public PortfolioResponse portfolio(Long userId) {
        bootstrap.ensure(userId);
        Account acc = accounts.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account not found"));
        List<Holding> hs = holdings.findByUserId(userId);
        Map<String, QuoteDto> quotes = hs.isEmpty() ? Map.of() : market.quotes();

        List<HoldingResponse> rows = new ArrayList<>();
        double invested = 0;
        double current = 0;
        for (Holding h : hs) {
            QuoteDto q = quotes.get(h.getSymbol());
            double price = q == null ? h.getAveragePrice() : q.price();
            double cost = h.getAveragePrice() * h.getQuantity();
            double value = price * h.getQuantity();
            invested += cost;
            current += value;
            rows.add(new HoldingResponse(h.getId(), h.getSymbol(), q == null ? h.getSymbol() : q.company(),
                    q == null ? "Other" : q.sector(), h.getQuantity(), Fees.round2(h.getAveragePrice()), price,
                    Fees.round2(value), Fees.round2(value - cost), cost == 0 ? 0 : Fees.round2((value - cost) / cost * 100),
                    q == null ? 0 : q.changePercent()));
        }
        rows.sort((a, b) -> Double.compare(b.value(), a.value()));
        return new PortfolioResponse(Fees.round2(acc.getCash()), Fees.round2(invested), Fees.round2(current),
                Fees.round2(current - invested), Fees.round2(acc.getCash() + current), rows);
    }

    public List<OrderResponse> orders(Long userId, int limit) {
        Map<String, QuoteDto> quotes = market.quotes();
        return orders.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, Math.max(1, Math.min(limit, 500))))
                .stream()
                .map(o -> toResponse(o, quotes.containsKey(o.getSymbol()) ? quotes.get(o.getSymbol()).company() : o.getSymbol()))
                .toList();
    }

    // ---- internal feeds for analytics-service ----

    public InternalPortfolio internalPortfolio(Long userId) {
        bootstrap.ensure(userId);
        Account acc = accounts.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found"));
        List<InternalPortfolio.RawHolding> raw = holdings.findByUserId(userId).stream()
                .map(h -> new InternalPortfolio.RawHolding(h.getSymbol(), h.getQuantity(), h.getAveragePrice()))
                .toList();
        return new InternalPortfolio(userId, acc.getCash(), raw);
    }

    public List<InternalOrder> internalOrders(Long userId) {
        return orders.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(o -> new InternalOrder(o.getId(), o.getSymbol(), o.getType().name(), o.getQuantity(),
                        o.getPrice(), o.getFee(), o.getRealizedPnl(), o.getCreatedAt()))
                .toList();
    }

    public List<EquityPoint> internalEquity(Long userId, int days) {
        Instant after = Instant.now().minus(Duration.ofDays(Math.max(1, Math.min(days, 30))));
        return equity.findByUserIdAndTsAfterOrderByTsAsc(userId, after).stream()
                .map(e -> new EquityPoint(e.getTs().toEpochMilli(), e.getEquity()))
                .toList();
    }

    // ---- equity snapshots ----

    public void snapshot(Long userId) {
        Account acc = accounts.findById(userId).orElse(null);
        if (acc == null) {
            return;
        }
        List<Holding> hs = holdings.findByUserId(userId);
        double value = 0;
        if (!hs.isEmpty()) {
            Map<String, QuoteDto> quotes = market.quotes();
            for (Holding h : hs) {
                QuoteDto q = quotes.get(h.getSymbol());
                value += h.getQuantity() * (q == null ? h.getAveragePrice() : q.price());
            }
        }
        save(acc, Fees.round2(acc.getCash() + value));
    }

    void save(Account acc, double totalEquity) {
        EquitySnapshot s = new EquitySnapshot();
        s.setUserId(acc.getUserId());
        s.setTs(Instant.now());
        s.setEquity(totalEquity);
        s.setCash(Fees.round2(acc.getCash()));
        equity.save(s);
    }

    private OrderResponse toResponse(TradeOrder o, String company) {
        return new OrderResponse(o.getId(), o.getSymbol(), company, o.getType().name(), o.getQuantity(), o.getPrice(),
                Fees.round2(o.getQuantity() * o.getPrice()), o.getFee(), o.getRealizedPnl(), o.getCreatedAt());
    }
}
