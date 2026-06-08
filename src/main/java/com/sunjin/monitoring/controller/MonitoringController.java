package com.sunjin.monitoring.controller;

import com.sunjin.monitoring.dto.DashboardSnapshot;
import com.sunjin.monitoring.dto.LineTelemetryFrame;
import com.sunjin.monitoring.dto.MachineSensorFrame;
import com.sunjin.monitoring.dto.MachineSimulationSettings;
import com.sunjin.monitoring.dto.PelletingLine;
import com.sunjin.monitoring.dto.PelletingSnapshot;
import com.sunjin.monitoring.dto.ServiceHealth;
import com.sunjin.monitoring.dto.UpdateMachineSimulationSettingsRequest;
import com.sunjin.monitoring.service.MonitoringService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/monitoring")
public class MonitoringController {

  private static final Duration HEARTBEAT_INTERVAL = Duration.ofSeconds(15);

  private final MonitoringService monitoringService;

  public MonitoringController(MonitoringService monitoringService) {
    this.monitoringService = monitoringService;
  }

  @GetMapping("/dashboard")
  public Mono<DashboardSnapshot> dashboard() {
    return Mono.fromSupplier(monitoringService::dashboardSnapshot);
  }

  @GetMapping("/pelleting")
  public Mono<PelletingSnapshot> pelleting() {
    return Mono.fromSupplier(monitoringService::pelletingSnapshot);
  }

  @GetMapping("/pelleting/lines/{lineId}")
  public Mono<PelletingLine> pelletingLine(@PathVariable String lineId) {
    return Mono.fromSupplier(() -> monitoringService.pelletingLine(lineId));
  }

  @GetMapping("/health")
  public Mono<ServiceHealth> health() {
    return Mono.just(new ServiceHealth("ok", "0.0.1-SNAPSHOT", "simulator+influxdb"));
  }

  @GetMapping("/settings/machines")
  public Mono<List<MachineSimulationSettings>> machineSettings() {
    return Mono.fromSupplier(monitoringService::machineSettings);
  }

  @GetMapping("/settings/machines/{machineId}")
  public Mono<MachineSimulationSettings> machineSettings(@PathVariable String machineId) {
    return Mono.fromSupplier(() -> monitoringService.machineSettings(machineId));
  }

  @PatchMapping("/settings/machines/{machineId}")
  public Mono<MachineSimulationSettings> updateMachineSettings(
      @PathVariable String machineId,
      @RequestBody UpdateMachineSimulationSettingsRequest request
  ) {
    return Mono.fromSupplier(() -> monitoringService.updateMachineSettings(machineId, request));
  }

  @GetMapping(value = "/stream/dashboard", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<Object>> dashboardStream() {
    Flux<ServerSentEvent<Object>> initial = Mono
        .fromSupplier(monitoringService::dashboardSnapshot)
        .map(snapshot -> event("dashboard.snapshot", snapshot))
        .flux();
    Flux<ServerSentEvent<Object>> updates = monitoringService.dashboardUpdates()
        .map(update -> event("dashboard.update", update));
    return Flux.concat(initial, Flux.merge(updates, heartbeat()));
  }

  @GetMapping(value = "/stream/pelleting", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<Object>> pelletingStream() {
    Flux<ServerSentEvent<Object>> initial = Mono
        .fromSupplier(monitoringService::pelletingSnapshot)
        .map(snapshot -> event("pelleting.snapshot", snapshot))
        .flux();
    Flux<ServerSentEvent<Object>> updates = monitoringService.pelletingUpdates()
        .map(update -> event("pelleting.update", update));
    return Flux.concat(initial, Flux.merge(updates, heartbeat()));
  }

  @GetMapping(value = "/stream/machines/{machineId}/sensors", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<Object>> machineSensorStream(@PathVariable String machineId) {
    MachineSensorFrame currentFrame = monitoringService.machineFrame(machineId);
    Flux<ServerSentEvent<Object>> initial = Mono.just(event("machine.sensors", currentFrame)).flux();
    Flux<ServerSentEvent<Object>> updates = monitoringService.machineUpdates(machineId)
        .map(frame -> event("machine.sensors", frame));
    return Flux.concat(initial, Flux.merge(updates, heartbeat()));
  }

  @GetMapping(value = "/stream/pelleting/lines/{lineId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<Object>> lineTelemetryStream(@PathVariable String lineId) {
    LineTelemetryFrame currentFrame = monitoringService.lineFrame(lineId);
    Flux<ServerSentEvent<Object>> initial = Mono.just(event("line.telemetry", currentFrame)).flux();
    Flux<ServerSentEvent<Object>> updates = monitoringService.lineUpdates(lineId)
        .map(frame -> event("line.telemetry", frame));
    return Flux.concat(initial, Flux.merge(updates, heartbeat()));
  }

  private Flux<ServerSentEvent<Object>> heartbeat() {
    return Flux.interval(HEARTBEAT_INTERVAL)
        .map(tick -> event("heartbeat", new Heartbeat(Instant.now().toString())));
  }

  private ServerSentEvent<Object> event(String eventName, Object data) {
    return ServerSentEvent.builder(data)
        .event(eventName)
        .build();
  }

  private record Heartbeat(String recordedAt) {
  }
}
