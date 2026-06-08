package com.sunjin.monitoring.dto;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MachineStatus {
  RUNNING("running"),
  WARNING("warning"),
  STOPPED("stopped");

  private final String value;

  MachineStatus(String value) {
    this.value = value;
  }

  @JsonValue
  public String value() {
    return value;
  }
}
