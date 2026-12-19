package com.acrist.happytrip.service;

import com.acrist.happytrip.exception.AppException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;

    private final Cache<String, AtomicInteger> attemptsByEmail = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofMinutes(1))
            .build();

    public void checkAttempt(String email){
        String key = email.toLowerCase(Locale.ROOT);
        AtomicInteger attempts = attemptsByEmail.get(key, ignored -> new AtomicInteger());

        if (attempts.incrementAndGet() > MAX_ATTEMPTS){
            throw new AppException(
                    "Слишком много попыток входа. Попробуйте через минуту.",
                    HttpStatus.TOO_MANY_REQUESTS
            );
        }
    }
}
