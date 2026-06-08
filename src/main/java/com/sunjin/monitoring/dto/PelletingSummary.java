package com.sunjin.monitoring.dto;

public record PelletingSummary(
    long running,
    long warning,
    long stopped
) {
}
