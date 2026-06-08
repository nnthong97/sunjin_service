package com.sunjin.monitoring.dto;

import java.util.List;

public record PelletingSnapshot(
    PelletingSummary summary,
    List<PelletingLine> lines
) {
}
