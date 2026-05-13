package com.example.demo.security;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

    private static final class WindowCounter {
        private long windowStartEpochSeconds;
        private int requestCount;
    }

    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();
    private final boolean enabled;
    private final int authMaxRequests;
    private final long authWindowSeconds;
    private final int apiMaxRequests;
    private final long apiWindowSeconds;

    public RateLimitService(
            @Value("${security.rate-limit.enabled:true}") boolean enabled,
            @Value("${security.rate-limit.auth.max-requests:5}") int authMaxRequests,
            @Value("${security.rate-limit.auth.window-seconds:60}") long authWindowSeconds,
            @Value("${security.rate-limit.api.max-requests:120}") int apiMaxRequests,
            @Value("${security.rate-limit.api.window-seconds:60}") long apiWindowSeconds) {
        this.enabled = enabled;
        this.authMaxRequests = authMaxRequests;
        this.authWindowSeconds = authWindowSeconds;
        this.apiMaxRequests = apiMaxRequests;
        this.apiWindowSeconds = apiWindowSeconds;
    }

    public RateLimitDecision evaluate(String clientKey, RateLimitPolicy policy) {
        if (!enabled) {
            return new RateLimitDecision(true, 0);
        }

        int maxRequests = policy == RateLimitPolicy.AUTH ? authMaxRequests : apiMaxRequests;
        long windowSeconds = policy == RateLimitPolicy.AUTH ? authWindowSeconds : apiWindowSeconds;

        long now = Instant.now().getEpochSecond();
        String key = policy.name() + ":" + clientKey;

        WindowCounter counter = counters.computeIfAbsent(key, ignored -> {
            WindowCounter created = new WindowCounter();
            created.windowStartEpochSeconds = now;
            created.requestCount = 0;
            return created;
        });

        synchronized (counter) {
            long elapsed = now - counter.windowStartEpochSeconds;
            if (elapsed >= windowSeconds) {
                counter.windowStartEpochSeconds = now;
                counter.requestCount = 0;
            }

            if (counter.requestCount >= maxRequests) {
                long retryAfter = Math.max(1, windowSeconds - (now - counter.windowStartEpochSeconds));
                return new RateLimitDecision(false, retryAfter);
            }

            counter.requestCount++;
            return new RateLimitDecision(true, 0);
        }
    }
}
