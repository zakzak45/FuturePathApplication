package com.futurepath.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple per-IP sliding window rate limiter for sensitive public endpoints.
 * Limits are tuned to block brute-force and abuse without blocking normal use.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;
    private static final long CLEANUP_INTERVAL_MS = 60_000;
    private static final int DEFAULT_LIMIT = 30;

    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();
    private volatile long lastCleanup = System.currentTimeMillis();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        int limit = limitForPath(path);
        if (limit <= 0) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = clientAddress(request) + ":" + path;
        long now = System.currentTimeMillis();
        cleanupStaleBuckets(now);
        Deque<Long> bucket = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());

        synchronized (bucket) {
            while (!bucket.isEmpty() && now - bucket.peekFirst() > WINDOW_MS) {
                bucket.pollFirst();
            }
            if (bucket.size() >= limit) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.setHeader("Retry-After", "60");
                response.getWriter().write(
                        "{\"status\":429,\"code\":\"RATE_LIMITED\","
                                + "\"message\":\"Too many requests. Please wait a minute and try again.\"}");
                return;
            }
            bucket.addLast(now);
        }

        filterChain.doFilter(request, response);
    }

    private String clientAddress(HttpServletRequest request) {
        // Requires server.forward-headers-strategy so proxy deployments report the real client.
        String address = request.getRemoteAddr();
        return address == null ? "unknown" : address;
    }

    private void cleanupStaleBuckets(long now) {
        if (now - lastCleanup < CLEANUP_INTERVAL_MS) {
            return;
        }
        synchronized (this) {
            if (now - lastCleanup < CLEANUP_INTERVAL_MS) {
                return;
            }
            lastCleanup = now;
            Iterator<ConcurrentHashMap.Entry<String, Deque<Long>>> iterator = buckets.entrySet().iterator();
            while (iterator.hasNext()) {
                ConcurrentHashMap.Entry<String, Deque<Long>> entry = iterator.next();
                Deque<Long> bucket = entry.getValue();
                synchronized (bucket) {
                    while (!bucket.isEmpty() && now - bucket.peekFirst() > WINDOW_MS) {
                        bucket.pollFirst();
                    }
                    if (bucket.isEmpty()) {
                        iterator.remove();
                    }
                }
            }
        }
    }

    private int limitForPath(String path) {
        if (path.equals("/api/auth/login") || path.equals("/api/auth/admin/login")) {
            return 10;
        }
        if (path.equals("/api/auth/register")) {
            return 5;
        }
        if (path.startsWith("/api/auth/forgot-password") || path.startsWith("/api/auth/reset-password")) {
            return 5;
        }
        if (path.equals("/api/auth/resend-verification")) {
            return 5;
        }
        if (path.equals("/api/auth/verify-email")) {
            return 20;
        }
        if (path.startsWith("/api/auth/2fa/")) {
            return 10;
        }
        if (path.startsWith("/api/application-requests") || path.startsWith("/api/payments/checkout")) {
            return DEFAULT_LIMIT;
        }
        return 0;
    }
}
