package com.sunjin.monitoring.service;

import java.util.List;

final class SimulatedLineState {

  final String id;
  final String name;
  final List<SimulatedMachineState> machines;

  SimulatedLineState(String id, String name, List<SimulatedMachineState> machines) {
    this.id = id;
    this.name = name;
    this.machines = machines;
  }
}
