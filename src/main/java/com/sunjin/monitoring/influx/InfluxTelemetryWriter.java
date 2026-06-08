package com.sunjin.monitoring.influx;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import com.sunjin.monitoring.config.InfluxProperties;
import com.sunjin.monitoring.dto.MachineSensorFrame;
import com.sunjin.monitoring.dto.SensorReading;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class InfluxTelemetryWriter {

  private static final Logger LOGGER = LoggerFactory.getLogger(InfluxTelemetryWriter.class);

  private final Optional<InfluxDBClient> client;
  private final InfluxProperties properties;

  public InfluxTelemetryWriter(Optional<InfluxDBClient> client, InfluxProperties properties) {
    this.client = client;
    this.properties = properties;
  }

  public Mono<Void> write(MachineSensorFrame frame) {
    if (client.isEmpty() || !properties.enabled()) {
      return Mono.empty();
    }

    List<Point> points = frame.readings().stream()
        .map(reading -> toPoint(frame, reading))
        .toList();

    Duration timeout = properties.writeTimeout() == null ? Duration.ofSeconds(2) : properties.writeTimeout();
    return Mono.fromRunnable(() -> client.get().getWriteApiBlocking().writePoints(points))
        .timeout(timeout)
        .doOnError(error -> LOGGER.warn("InfluxDB telemetry write failed: {}", error.getMessage()))
        .onErrorResume(error -> Mono.empty())
        .subscribeOn(Schedulers.boundedElastic())
        .then();
  }

  private Point toPoint(MachineSensorFrame frame, SensorReading reading) {
    return Point.measurement("plc_sensor_reading")
        .addTag("lineId", frame.lineId())
        .addTag("machineId", reading.machineId())
        .addTag("sensorId", reading.sensorId())
        .addTag("label", reading.label())
        .addTag("status", reading.status().value())
        .addField("value", reading.value())
        .addField("upperLimit", reading.upperLimit())
        .addField("lowerLimit", reading.lowerLimit())
        .time(Instant.parse(reading.recordedAt()), WritePrecision.MS);
  }
}
