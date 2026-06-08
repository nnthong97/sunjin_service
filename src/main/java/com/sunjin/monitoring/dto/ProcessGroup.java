package com.sunjin.monitoring.dto;

import java.util.List;

public record ProcessGroup(
    String id,
    String name,
    MachineAsset asset,
    MachineStatus status,
    List<ProcessLine> lines
) {
}
