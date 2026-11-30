package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.client.ServiceClient;
import com.adityansh.tradenest.common.dto.QuoteDto;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class MarketData {

    private static final ParameterizedTypeReference<List<QuoteDto>> LIST = new ParameterizedTypeReference<>() {
    };

    private final ServiceClient market;

    public MarketData(ServiceClient marketClient) {
        this.market = marketClient;
    }

    public Map<String, QuoteDto> quotes() {
        Map<String, QuoteDto> map = new HashMap<>();
        List<QuoteDto> list = market.get("/internal/quotes", LIST);
        if (list != null) {
            for (QuoteDto q : list) {
                map.put(q.symbol(), q);
            }
        }
        return map;
    }

    public QuoteDto quote(String symbol) {
        return market.get("/internal/quotes/{s}", QuoteDto.class, symbol);
    }
}
