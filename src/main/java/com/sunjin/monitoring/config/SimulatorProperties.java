package com.sunjin.monitoring.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "monitoring.simulator")
public record SimulatorProperties(
    boolean enabled,
    Duration interval,
    int trendWindowSize
) {
}
