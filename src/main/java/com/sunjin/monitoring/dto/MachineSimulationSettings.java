package com.sunjin.monitoring.dto;

public record MachineSimulationSettings(
    String machineId,
    String machineName,
    String lineId,
    boolean sensorOff,
    ThresholdSimulationMode thresholdMode
) {
}
