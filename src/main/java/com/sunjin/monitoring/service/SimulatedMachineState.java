package com.sunjin.monitoring.service;

import com.sunjin.monitoring.dto.MachineAsset;
import com.sunjin.monitoring.dto.ThresholdSimulationMode;

final class SimulatedMachineState {

  final String id;
  final String name;
  final MachineAsset asset;
  final String lineId;
  final double temperatureUpperLimit;
  final double temperatureLowerLimit;
  final double ampereUpperLimit;
  final double ampereLowerLimit;
  final TrendWindow temperatureTrend;
  final TrendWindow ampereTrend;
  volatile boolean sensorOff;
  volatile ThresholdSimulationMode thresholdMode = ThresholdSimulationMode.NORMAL;
  double temperature;
  double ampere;

  SimulatedMachineState(
      String id,
      String name,
      MachineAsset asset,
      String lineId,
      double temperature,
      double ampere,
      double temperatureUpperLimit,
      double temperatureLowerLimit,
      double ampereUpperLimit,
      double ampereLowerLimit,
      int trendWindowSize
  ) {
    this.id = id;
    this.name = name;
    this.asset = asset;
    this.lineId = lineId;
    this.temperature = temperature;
    this.ampere = ampere;
    this.temperatureUpperLimit = temperatureUpperLimit;
    this.temperatureLowerLimit = temperatureLowerLimit;
    this.ampereUpperLimit = ampereUpperLimit;
    this.ampereLowerLimit = ampereLowerLimit;
    this.temperatureTrend = new TrendWindow(trendWindowSize, seedTrend(temperature, 1.7));
    this.ampereTrend = new TrendWindow(trendWindowSize, seedTrend(ampere, 0.7));
  }

  private static java.util.List<Double> seedTrend(double center, double spread) {
    java.util.List<Double> points = new java.util.ArrayList<>();
    for (int i = 23; i >= 0; i--) {
      double wave = Math.sin(i / 3.0) * spread;
      points.add(center - wave);
    }
    return points;
  }
}
