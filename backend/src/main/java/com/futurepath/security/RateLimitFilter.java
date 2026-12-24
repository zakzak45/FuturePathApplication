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

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int LIMIT = 20;
    private static final long WINDOW_MS = 60_000;
    private static final long CLEANUP_INTERVAL_MS = 60_000;

    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();
    private volatile long lastCleanup = System.currentTimeMillis();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!isLimitedPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = request.getRemoteAddr() + ":" + path;
        long now = System.currentTimeMillis();
        cleanupStaleBuckets(now);
        Deque<Long> bucket = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());

        synchronized (bucket) {
            while (!bucket.isEmpty() && now - bucket.peekFirst() > WINDOW_MS) {
                bucket.pollFirst();
            }
            if (bucket.size() >= LIMIT) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"status\":429,\"code\":\"RATE_LIMITED\","
                                + "\"message\":\"Too many requests. Please wait a minute and try again.\"}");
                return;
            }
            bucket.addLast(now);
        }

        filterChain.doFilter(request, response);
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

    private boolean isLimitedPath(String path) {
        return path.startsWith("/api/auth/login")
                || path.startsWith("/api/auth/admin/login")
                || path.startsWith("/api/auth/register")
                || path.startsWith("/api/auth/forgot-password")
                || path.startsWith("/api/auth/reset-password");
    }
}
