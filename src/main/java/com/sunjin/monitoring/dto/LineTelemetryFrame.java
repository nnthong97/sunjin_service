package com.sunjin.monitoring.dto;

import java.util.List;

public record LineTelemetryFrame(
    String lineId,
    MachineStatus status,
    List<MachineSensorFrame> machines,
    String recordedAt
) {
}
