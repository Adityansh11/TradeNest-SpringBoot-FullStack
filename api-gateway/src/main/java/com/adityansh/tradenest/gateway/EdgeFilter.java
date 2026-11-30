package com.adityansh.tradenest.gateway;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Security headers on every response + a simple per-IP request limit on /api/**. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EdgeFilter extends OncePerRequestFilter {

    private static final int MAX_PER_MINUTE = 600;

    private final ConcurrentHashMap<String, AtomicInteger> counters = new ConcurrentHashMap<>();
    private volatile long window = System.currentTimeMillis() / 60_000;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("X-Frame-Options", "DENY");
        res.setHeader("Referrer-Policy", "no-referrer");
        res.setHeader("Content-Security-Policy",
                "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; "
                        + "connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'");

        if (req.getRequestURI().startsWith("/api/")) {
            long now = System.currentTimeMillis() / 60_000;
            if (now != window) {
                synchronized (this) {
                    if (now != window) {
                        counters.clear();
                        window = now;
                    }
                }
            }
            int n = counters.computeIfAbsent(req.getRemoteAddr(), k -> new AtomicInteger()).incrementAndGet();
            if (n > MAX_PER_MINUTE) {
                res.setStatus(429);
                res.setContentType("application/json");
                res.getWriter().write("{\"message\":\"Too many requests. Slow down a little.\"}");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
