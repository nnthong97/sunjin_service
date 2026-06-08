package com.sunjin.monitoring.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ThresholdSimulationMode {
  NORMAL("normal"),
  UP("up"),
  DOWN("down");

  private final String value;

  ThresholdSimulationMode(String value) {
    this.value = value;
  }

  @JsonValue
  public String value() {
    return value;
  }

  @JsonCreator
  public static ThresholdSimulationMode fromValue(String value) {
    if (value == null) {
      return null;
    }
    for (ThresholdSimulationMode mode : values()) {
      if (mode.value.equals(value)) {
        return mode;
      }
    }
    throw new IllegalArgumentException("Unsupported threshold simulation mode: " + value);
  }
}
