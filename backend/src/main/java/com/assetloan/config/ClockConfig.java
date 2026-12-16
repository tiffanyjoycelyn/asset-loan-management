package com.assetloan.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Satu sumber waktu untuk seluruh aplikasi, supaya "hari ini" konsisten (zona kantor)
 * dan mudah di-mock saat unit test.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(AppProperties properties) {
        return Clock.system(ZoneId.of(properties.timezone()));
    }
}
