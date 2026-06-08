package com.sunjin.monitoring.dto;

public record Consumable(
    String name,
    double percent,
    ConsumableStatus status
) {
}
