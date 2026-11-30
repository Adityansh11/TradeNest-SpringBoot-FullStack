package com.adityansh.tradenest.gateway;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Public status page data: which microservices are up and how fast they answer. */
@RestController
public class SystemHealthController {

    private final RouteTable routes;
    private final RestClient client;

    public SystemHealthController(RouteTable routes) {
        this.routes = routes;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(800);
        f.setReadTimeout(1500);
        this.client = RestClient.builder().requestFactory(f).build();
    }

    @GetMapping("/gateway/health")
    public Map<String, Object> health() {
        List<CompletableFuture<Map<String, Object>>> futures = new ArrayList<>();
        routes.services().forEach((name, url) -> futures.add(CompletableFuture.supplyAsync(() -> probe(name, url))));
        List<Map<String, Object>> list = futures.stream().map(CompletableFuture::join)
                .sorted((a, b) -> ((String) a.get("service")).compareTo((String) b.get("service"))).toList();
        boolean allUp = list.stream().allMatch(m -> "UP".equals(m.get("status")));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", allUp ? "UP" : "DEGRADED");
        out.put("gateway", "UP");
        out.put("services", list);
        return out;
    }

    private Map<String, Object> probe(String name, String url) {
        long t = System.nanoTime();
        String status;
        try {
            client.get().uri(url + "/actuator/health").retrieve().toBodilessEntity();
            status = "UP";
        } catch (RuntimeException e) {
            status = "DOWN";
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("service", name);
        m.put("status", status);
        m.put("port", portOf(url));
        m.put("latencyMs", (System.nanoTime() - t) / 1_000_000);
        return m;
    }

    private static String portOf(String url) {
        int i = url.lastIndexOf(':');
        return i > 6 ? url.substring(i + 1).replaceAll("[^0-9]", "") : "";
    }
}
