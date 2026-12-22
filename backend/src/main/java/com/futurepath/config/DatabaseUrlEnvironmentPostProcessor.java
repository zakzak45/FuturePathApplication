package com.futurepath.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.HashMap;
import java.util.Map;

/**
 * Converts provider database URLs (Heroku, Supabase) to JDBC URLs.
 * Example: postgres://user:pass@host:5432/db?sslmode=require
 * becomes jdbc:postgresql://user:pass@host:5432/db?sslmode=require
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String DATASOURCE_URL = "spring.datasource.url";
    private static final String JDBC_POSTGRES_PREFIX = "jdbc:postgresql://";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String url = environment.getProperty(DATASOURCE_URL);
        String normalized = normalize(url);
        if (normalized == null || normalized.equals(url)) {
            return;
        }
        Map<String, Object> properties = new HashMap<>();
        properties.put(DATASOURCE_URL, normalized);
        environment.getPropertySources().addFirst(
                new MapPropertySource("normalizedDatabaseUrl", properties));
    }

    static String normalize(String url) {
        if (url == null || url.isBlank()) {
            return url;
        }
        String result = url.trim();
        if (result.startsWith("postgres://")) {
            result = JDBC_POSTGRES_PREFIX + result.substring("postgres://".length());
        } else if (result.startsWith("postgresql://")) {
            result = JDBC_POSTGRES_PREFIX + result.substring("postgresql://".length());
        }
        if (!result.startsWith(JDBC_POSTGRES_PREFIX)) {
            return result;
        }
        if (result.contains("sslmode=") || isLocalHost(result)) {
            return result;
        }
        return result + (result.contains("?") ? "&" : "?") + "sslmode=require";
    }

    private static boolean isLocalHost(String jdbcUrl) {
        String rest = jdbcUrl.substring(JDBC_POSTGRES_PREFIX.length());
        String hostAndPort = rest.split("/", 2)[0];
        String host = hostAndPort.split(":", 2)[0];
        int at = host.lastIndexOf('@');
        if (at >= 0) {
            host = host.substring(at + 1);
        }
        return host.equals("localhost") || host.equals("127.0.0.1") || host.equals("::1");
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
