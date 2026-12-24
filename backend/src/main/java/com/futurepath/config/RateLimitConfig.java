package com.futurepath.config;

import org.springframework.context.annotation.Configuration;

/**
 * Rate limiting configuration for FuturePath API endpoints.
 * 
 * Configuration is defined in application.yml:
 * resilience4j:
 *   ratelimiter:
 *     instances:
 *       forgotPassword:
 *         limitForPeriod: 3
 *         limitRefreshPeriod: 15m
 *         timeoutDuration: 100ms
 */
@Configuration
public class RateLimitConfig {
    // Resilience4j auto-configures based on application.yml
    // No additional beans needed for basic setup
}
