package com.sunjin.monitoring.dto;

import java.util.List;

public record Machine(
    String id,
    String name,
    MachineAsset asset,
    MachineStatus status,
    List<MachineMetric> metrics,
    TrendSeries temperatureTrend,
    TrendSeries ampereTrend
) {
}
