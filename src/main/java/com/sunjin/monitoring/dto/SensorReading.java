package com.sunjin.monitoring.dto;

public record SensorReading(
    String machineId,
    String sensorId,
    String label,
    double value,
    String unit,
    MachineStatus status,
    Double upperLimit,
    Double lowerLimit,
    String recordedAt
) {
}
