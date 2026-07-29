package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.exception.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {
    private final StringRedisTemplate redis;
    private final ConcurrentHashMap<String, LocalWindow> local = new ConcurrentHashMap<>();

    public RateLimitService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void check(String key, int maximum, Duration window) {
        long count;
        try {
            String redisKey = "rate:" + key;
            Long current = redis.opsForValue().increment(redisKey);
            if (current != null && current == 1) redis.expire(redisKey, window);
            count = current == null ? 1 : current;
        } catch (DataAccessException exception) {
            count = localCount(key, window);
        }
        if (count > maximum) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "操作过于频繁，请稍后重试");
        }
    }

    private int localCount(String key, Duration window) {
        Instant now = Instant.now();
        LocalWindow state = local.compute(key, (ignored, existing) -> {
            if (existing == null || existing.expiresAt.isBefore(now)) {
                return new LocalWindow(now.plus(window), new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        if (local.size() > 10_000) local.entrySet().removeIf(entry -> entry.getValue().expiresAt.isBefore(now));
        return state.count.get();
    }

    private record LocalWindow(Instant expiresAt, AtomicInteger count) {}
}
