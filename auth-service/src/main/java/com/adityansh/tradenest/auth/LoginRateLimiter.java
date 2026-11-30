package com.adityansh.tradenest.auth;

import com.adityansh.tradenest.common.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory sliding-window limiter for failed logins (per username and per client IP). */
@Component
public class LoginRateLimiter {

    private static final long WINDOW_MS = 5 * 60 * 1000L;
    private static final int MAX_PER_USER = 8;
    private static final int MAX_PER_IP = 30;

    private final ConcurrentHashMap<String, Deque<Long>> failures = new ConcurrentHashMap<>();

    public void check(String username, String ip) {
        if (count("u:" + username) >= MAX_PER_USER || count("i:" + ip) >= MAX_PER_IP) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts. Please wait a few minutes and try again.");
        }
    }

    public void recordFailure(String username, String ip) {
        add("u:" + username);
        add("i:" + ip);
    }

    public void reset(String username) {
        failures.remove("u:" + username);
    }

    private int count(String key) {
        Deque<Long> q = failures.get(key);
        if (q == null) {
            return 0;
        }
        synchronized (q) {
            prune(q);
            return q.size();
        }
    }

    private void add(String key) {
        Deque<Long> q = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            prune(q);
            q.addLast(System.currentTimeMillis());
        }
        if (failures.size() > 10_000) {
            failures.entrySet().removeIf(e -> count(e.getKey()) == 0);
        }
    }

    private void prune(Deque<Long> q) {
        long cutoff = System.currentTimeMillis() - WINDOW_MS;
        while (!q.isEmpty() && q.peekFirst() < cutoff) {
            q.pollFirst();
        }
    }
}
