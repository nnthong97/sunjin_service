package com.sunjin.monitoring.dto;

public record ProcessLine(
    String id,
    String name,
    int unitCount,
    MachineStatus status
) {
}
