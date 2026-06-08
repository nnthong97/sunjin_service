package com.sunjin.monitoring.dto;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ConsumableStatus {
  LOW("low"),
  OUT("out");

  private final String value;

  ConsumableStatus(String value) {
    this.value = value;
  }

  @JsonValue
  public String value() {
    return value;
  }
}
