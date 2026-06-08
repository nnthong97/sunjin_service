package com.sunjin.monitoring.dto;

public record ProductionProgress(
    double producedTon,
    double targetTon,
    double currentPercent
) {
}
