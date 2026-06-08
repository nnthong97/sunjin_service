package com.sunjin.monitoring.dto;

import java.util.List;

public record MachineSensorFrame(
    String machineId,
    String lineId,
    MachineStatus status,
    List<SensorReading> readings,
    String recordedAt
) {
}
