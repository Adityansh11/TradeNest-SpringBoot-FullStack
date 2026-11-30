package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.dto.EquityPoint;
import com.adityansh.tradenest.common.dto.InternalOrder;
import com.adityansh.tradenest.common.dto.InternalPortfolio;
import com.adityansh.tradenest.common.web.AuthUser;
import com.adityansh.tradenest.trading.dto.OrderResponse;
import com.adityansh.tradenest.trading.dto.PortfolioResponse;
import com.adityansh.tradenest.trading.dto.TradeRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Every /api/me/** endpoint works on the user id inside the verified JWT, never on an id from the URL,
 * so one user can never read or trade for another.
 */
@RestController
public class TradingController {

    private final TradingService service;

    public TradingController(TradingService service) {
        this.service = service;
    }

    @GetMapping("/api/me/portfolio")
    public PortfolioResponse portfolio(@AuthenticationPrincipal AuthUser me) {
        return service.portfolio(me.id());
    }

    @GetMapping("/api/me/orders")
    public List<OrderResponse> orders(@AuthenticationPrincipal AuthUser me, @RequestParam(defaultValue = "100") int limit) {
        return service.orders(me.id(), limit);
    }

    @PostMapping("/api/me/buy")
    public OrderResponse buy(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody TradeRequest request) {
        return service.trade(me.id(), request, TradeOrder.Type.BUY);
    }

    @PostMapping("/api/me/sell")
    public OrderResponse sell(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody TradeRequest request) {
        return service.trade(me.id(), request, TradeOrder.Type.SELL);
    }

    // ----- internal (X-Internal-Key only) -----

    @GetMapping("/internal/users/{id}/portfolio")
    public InternalPortfolio internalPortfolio(@PathVariable Long id) {
        return service.internalPortfolio(id);
    }

    @GetMapping("/internal/users/{id}/orders")
    public List<InternalOrder> internalOrders(@PathVariable Long id) {
        return service.internalOrders(id);
    }

    @GetMapping("/internal/users/{id}/equity")
    public List<EquityPoint> internalEquity(@PathVariable Long id, @RequestParam(defaultValue = "7") int days) {
        return service.internalEquity(id, days);
    }
}
