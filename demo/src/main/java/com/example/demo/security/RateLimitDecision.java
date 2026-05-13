package com.example.demo.security;

public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {
}
