package com.sunjin.monitoring.dto;

public record StatusFrame(
    String machineId,
    String lineId,
    MachineStatus status,
    String recordedAt
) {
}
