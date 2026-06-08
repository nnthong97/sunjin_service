package com.sunjin.monitoring.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "monitoring.cors")
public record MonitoringCorsProperties(List<String> allowedOrigins) {
}
