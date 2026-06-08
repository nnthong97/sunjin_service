package com.sunjin.monitoring.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "monitoring.influx")
public record InfluxProperties(
    boolean enabled,
    String url,
    String token,
    String org,
    String bucket,
    Duration writeTimeout
) {
}
