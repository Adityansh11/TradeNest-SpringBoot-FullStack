package com.adityansh.tradenest.market;

import com.adityansh.tradenest.common.dto.QuoteDto;
import com.adityansh.tradenest.common.model.StockProfile;
import com.adityansh.tradenest.common.web.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Public market data, internal quote feed for other services, and admin controls. */
@RestController
public class MarketController {

    private final StockRepository stocks;
    private final MarketEngine engine;

    public MarketController(StockRepository stocks, MarketEngine engine) {
        this.stocks = stocks;
        this.engine = engine;
    }

    // ----- public -----

    @GetMapping("/api/stocks")
    public List<QuoteDto> all() {
        return stocks.findAll().stream().map(MarketController::toDto).toList();
    }

    @GetMapping("/api/stocks/{symbol}")
    public QuoteDto one(@PathVariable String symbol) {
        return toDto(find(symbol));
    }

    @GetMapping("/api/stocks/{symbol}/history")
    public List<Tick> history(@PathVariable String symbol, @RequestParam(defaultValue = "120") int limit) {
        find(symbol);
        return engine.history(symbol, Math.min(limit, 600));
    }

    @GetMapping("/api/market/status")
    public MarketStatus status() {
        return engine.status();
    }

    @GetMapping("/api/market/index")
    public List<Tick> index(@RequestParam(defaultValue = "120") int limit) {
        return engine.indexHistory(Math.min(limit, 600));
    }

    @GetMapping("/api/market/events")
    public List<MarketEvent> events() {
        return engine.events();
    }

    // ----- internal (X-Internal-Key) -----

    @GetMapping("/internal/quotes")
    public List<QuoteDto> internalQuotes() {
        return all();
    }

    @GetMapping("/internal/quotes/{symbol}")
    public QuoteDto internalQuote(@PathVariable String symbol) {
        return one(symbol);
    }

    // ----- admin (ROLE_ADMIN) -----

    public record EventRequest(String sector,
                               @NotNull @DecimalMin("-25") @DecimalMax("25") Double impactPct,
                               @Size(max = 140) String headline) {
    }

    public record RegimeRequest(@NotNull MarketEngine.Regime regime) {
    }

    @PostMapping("/api/admin/market/event")
    public MarketEvent event(@Valid @RequestBody EventRequest r) {
        return engine.injectEvent(r.sector(), r.impactPct(), r.headline());
    }

    @PostMapping("/api/admin/market/regime")
    public Map<String, String> regime(@Valid @RequestBody RegimeRequest r) {
        engine.setRegime(r.regime());
        return Map.of("regime", r.regime().name());
    }

    private Stock find(String symbol) {
        return stocks.findBySymbol(symbol.trim().toUpperCase())
                .orElseThrow(() -> ApiException.notFound("Stock not found: " + symbol));
    }

    private static QuoteDto toDto(Stock s) {
        StockProfile p = StockProfile.of(s.getSymbol());
        return new QuoteDto(s.getSymbol(), s.getCompany(), s.getSector(), s.getPrice(),
                s.getChangePercent(), p.annualVol(), p.beta());
    }
}
