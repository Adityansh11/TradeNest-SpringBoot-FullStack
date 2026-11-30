package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.analytics.engine.MarketQuote;
import com.adityansh.tradenest.analytics.engine.PortfolioSnapshot;
import com.adityansh.tradenest.analytics.engine.Position;
import com.adityansh.tradenest.common.client.ServiceClient;
import com.adityansh.tradenest.common.dto.EquityPoint;
import com.adityansh.tradenest.common.dto.InternalOrder;
import com.adityansh.tradenest.common.dto.InternalPortfolio;
import com.adityansh.tradenest.common.dto.QuoteDto;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All data comes from the trading and market services; analytics owns no database. */
@Component
public class DataGateway {

    private static final ParameterizedTypeReference<List<QuoteDto>> QUOTES = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<InternalOrder>> ORDERS = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<EquityPoint>> EQUITY = new ParameterizedTypeReference<>() {
    };

    private final ServiceClient trading;
    private final ServiceClient market;

    public DataGateway(@Qualifier("tradingClient") ServiceClient trading, @Qualifier("marketClient") ServiceClient market) {
        this.trading = trading;
        this.market = market;
    }

    public Map<String, QuoteDto> quotes() {
        Map<String, QuoteDto> map = new HashMap<>();
        List<QuoteDto> list = market.get("/internal/quotes", QUOTES);
        if (list != null) {
            list.forEach(q -> map.put(q.symbol(), q));
        }
        return map;
    }

    public List<InternalOrder> orders(Long userId) {
        List<InternalOrder> list = trading.get("/internal/users/{id}/orders", ORDERS, userId);
        return list == null ? List.of() : list;
    }

    public List<EquityPoint> equity(Long userId, int days) {
        List<EquityPoint> list = trading.get("/internal/users/{id}/equity?days={d}", EQUITY, userId, days);
        return list == null ? List.of() : list;
    }

    public PortfolioSnapshot snapshot(Long userId, Map<String, QuoteDto> quotes) {
        InternalPortfolio p = trading.get("/internal/users/{id}/portfolio", InternalPortfolio.class, userId);
        List<Position> positions = new ArrayList<>();
        for (InternalPortfolio.RawHolding h : p.holdings()) {
            QuoteDto q = quotes.get(h.symbol());
            if (q == null) {
                positions.add(new Position(h.symbol(), "Other", h.quantity(), h.averagePrice(), h.averagePrice(), 0.25, 1.0));
            } else {
                positions.add(new Position(h.symbol(), q.sector(), h.quantity(), h.averagePrice(), q.price(), q.annualVol(), q.beta()));
            }
        }
        return new PortfolioSnapshot(p.cash(), positions);
    }

    public MarketQuote toQuote(QuoteDto q) {
        return q == null ? null : new MarketQuote(q.symbol(), q.sector(), q.price(), q.annualVol(), q.beta());
    }
}
