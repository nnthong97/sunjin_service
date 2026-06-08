package com.sunjin.monitoring.dto;

public record FailedBatch(
    String time,
    String code,
    String line,
    String issue
) {
}
