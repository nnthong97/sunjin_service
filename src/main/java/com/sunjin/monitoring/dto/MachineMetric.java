package com.sunjin.monitoring.dto;

public record MachineMetric(
    String label,
    double value,
    String unit,
    MetricColor color
) {
}
