package com.sunjin.monitoring.dto;

public record UpdateMachineSimulationSettingsRequest(
    Boolean sensorOff,
    ThresholdSimulationMode thresholdMode
) {
}
