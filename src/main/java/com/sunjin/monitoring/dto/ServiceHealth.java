package com.sunjin.monitoring.dto;

public record ServiceHealth(
    String status,
    String version,
    String dataSource
) {
}
