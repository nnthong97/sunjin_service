package com.sunjin.monitoring.dto;

import java.util.List;

public record DashboardSnapshot(
    ProductionProgress progress,
    List<ProcessGroup> processGroups,
    QualitySummary quality,
    List<Consumable> consumables,
    List<ActivityAlert> alerts
) {
}
