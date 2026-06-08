package com.sunjin.monitoring.dto;

import java.util.List;

public record QualitySummary(
    double pass,
    double pending,
    double failed,
    List<FailedBatch> failedBatches
) {
}
