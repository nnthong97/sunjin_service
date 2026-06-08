package com.sunjin.monitoring.dto;

import java.util.List;

public record TrendSeries(
    String unit,
    String label,
    double upperLimit,
    double lowerLimit,
    List<Double> points
) {
}
