package com.sunjin.monitoring.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

final class TrendWindow {

  private final int maxSize;
  private final Deque<Double> points = new ArrayDeque<>();

  TrendWindow(int maxSize, List<Double> seed) {
    this.maxSize = maxSize;
    seed.forEach(this::add);
  }

  void add(double value) {
    if (points.size() == maxSize) {
      points.removeFirst();
    }
    points.addLast(round(value));
  }

  List<Double> values() {
    return new ArrayList<>(points);
  }

  private double round(double value) {
    return Math.round(value * 10.0) / 10.0;
  }
}
