package com.sunjin.monitoring.dto;

public record ActivityAlert(
    String time,
    String source,
    String message
) {
}
