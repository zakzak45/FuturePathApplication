package com.futurepath.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseUrlEnvironmentPostProcessorTest {

    @Test
    void convertsSupabasePostgresUrlToJdbcUrl() {
        assertEquals(
                "jdbc:postgresql://user:pass@aws.pooler.supabase.com:6543/postgres?sslmode=require",
                DatabaseUrlEnvironmentPostProcessor.normalize(
                        "postgresql://user:pass@aws.pooler.supabase.com:6543/postgres?sslmode=require"));
    }

    @Test
    void convertsHerokuUrlAndAddsSslMode() {
        assertEquals(
                "jdbc:postgresql://user:pass@ec2-1-2-3-4.compute-1.amazonaws.com:5432/db?sslmode=require",
                DatabaseUrlEnvironmentPostProcessor.normalize(
                        "postgres://user:pass@ec2-1-2-3-4.compute-1.amazonaws.com:5432/db"));
    }

    @Test
    void leavesLocalAndH2UrlsUnchanged() {
        assertEquals("jdbc:postgresql://localhost:5432/db",
                DatabaseUrlEnvironmentPostProcessor.normalize("jdbc:postgresql://localhost:5432/db"));
        assertEquals("h2:mem:futurePathDb",
                DatabaseUrlEnvironmentPostProcessor.normalize("h2:mem:futurePathDb"));
    }
}
