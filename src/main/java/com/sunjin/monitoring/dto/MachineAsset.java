package com.sunjin.monitoring.dto;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MachineAsset {
  FACTORY("factory"),
  STORAGE("storage"),
  GRINDING("grinding"),
  COARSE_MIXING("coarse-mixing"),
  FINE_MIXING("fine-mixing"),
  PELLETING("pelleting"),
  PACKING("packing"),
  STEAM_PRESS("steam-press"),
  PELLET_PRESS("pellet-press"),
  COOLER("cooler");

  private final String value;

  MachineAsset(String value) {
    this.value = value;
  }

  @JsonValue
  public String value() {
    return value;
  }
}
