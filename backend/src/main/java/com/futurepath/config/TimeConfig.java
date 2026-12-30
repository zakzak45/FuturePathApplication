package com.futurepath.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    public static final ZoneId SOUTH_AFRICA_ZONE = ZoneId.of("Africa/Johannesburg");

    @Bean
    public Clock applicationClock() {
        return Clock.system(SOUTH_AFRICA_ZONE);
    }
}
