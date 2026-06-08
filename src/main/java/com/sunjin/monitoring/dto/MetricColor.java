package com.sunjin.monitoring.dto;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MetricColor {
  GREEN("green"),
  BLUE("blue"),
  RED("red");

  private final String value;

  MetricColor(String value) {
    this.value = value;
  }

  @JsonValue
  public String value() {
    return value;
  }
}
