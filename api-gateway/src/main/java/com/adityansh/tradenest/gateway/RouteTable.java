package com.adityansh.tradenest.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Maps URL prefixes to services. Longest prefix wins. */
@Component
public class RouteTable {

    public record Route(String prefix, String service, String target, boolean open, boolean admin) {
        boolean matches(String path) {
            return path.equals(prefix) || path.startsWith(prefix + "/");
        }
    }

    private final List<Route> routes;
    private final Map<String, String> services;

    public RouteTable(@Value("${tradenest.services.auth-url}") String auth,
                      @Value("${tradenest.services.market-url}") String market,
                      @Value("${tradenest.services.trading-url}") String trading,
                      @Value("${tradenest.services.analytics-url}") String analytics) {
        this.services = Map.of("auth-service", auth, "market-service", market,
                "trading-service", trading, "analytics-service", analytics);
        this.routes = List.of(
                new Route("/api/auth", "auth-service", auth, true, false),
                new Route("/api/me", "auth-service", auth, false, false),
                new Route("/api/me/portfolio", "trading-service", trading, false, false),
                new Route("/api/me/orders", "trading-service", trading, false, false),
                new Route("/api/me/buy", "trading-service", trading, false, false),
                new Route("/api/me/sell", "trading-service", trading, false, false),
                new Route("/api/me/risk", "analytics-service", analytics, false, false),
                new Route("/api/me/whatif", "analytics-service", analytics, false, false),
                new Route("/api/me/analytics", "analytics-service", analytics, false, false),
                new Route("/api/me/insights", "analytics-service", analytics, false, false),
                new Route("/api/stocks", "market-service", market, true, false),
                new Route("/api/market", "market-service", market, true, false),
                new Route("/api/admin", "market-service", market, false, true)
        ).stream().sorted(Comparator.comparingInt((Route r) -> r.prefix().length()).reversed()).toList();
    }

    public Route find(String path) {
        for (Route r : routes) {
            if (r.matches(path)) {
                return r;
            }
        }
        return null;
    }

    public Map<String, String> services() {
        return services;
    }
}
