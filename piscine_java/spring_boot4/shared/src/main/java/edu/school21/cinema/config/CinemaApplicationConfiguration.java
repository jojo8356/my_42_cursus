package edu.school21.cinema.config;

import org.springframework.context.annotation.Bean;

import java.time.Clock;

@org.springframework.context.annotation.Configuration
public class CinemaApplicationConfiguration {
    @Bean
    public Clock cinemaClock() {
        return Clock.systemUTC();
    }
}
