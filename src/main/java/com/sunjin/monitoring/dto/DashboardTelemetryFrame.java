package com.sunjin.monitoring.dto;

import java.util.List;

public record DashboardTelemetryFrame(
    ProductionProgress progress,
    List<ProcessGroup> processGroups,
    QualitySummary quality,
    List<Consumable> consumables,
    List<ActivityAlert> alerts,
    String recordedAt
) {
}
