package com.adityansh.tradenest.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Service-to-service calls under /internal/** must carry the shared X-Internal-Key header. */
public class InternalKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Internal-Key";

    private final byte[] key;

    public InternalKeyFilter(String key) {
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (req.getRequestURI().startsWith("/internal/")) {
            String given = req.getHeader(HEADER);
            boolean ok = given != null && MessageDigest.isEqual(key, given.getBytes(StandardCharsets.UTF_8));
            if (!ok) {
                res.setStatus(403);
                res.setContentType("application/json");
                res.getWriter().write("{\"message\":\"Forbidden\"}");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
