package com.sunjin.monitoring.dto;

import java.util.List;

public record PelletingLine(
    String id,
    String name,
    MachineStatus status,
    List<Machine> machines
) {
}
