package com.sunjin.monitoring.service;

import com.sunjin.monitoring.config.SimulatorProperties;
import com.sunjin.monitoring.dto.ActivityAlert;
import com.sunjin.monitoring.dto.Consumable;
import com.sunjin.monitoring.dto.ConsumableStatus;
import com.sunjin.monitoring.dto.DashboardSnapshot;
import com.sunjin.monitoring.dto.DashboardTelemetryFrame;
import com.sunjin.monitoring.dto.FailedBatch;
import com.sunjin.monitoring.dto.LineTelemetryFrame;
import com.sunjin.monitoring.dto.Machine;
import com.sunjin.monitoring.dto.MachineAsset;
import com.sunjin.monitoring.dto.MachineMetric;
import com.sunjin.monitoring.dto.MachineSensorFrame;
import com.sunjin.monitoring.dto.MachineSimulationSettings;
import com.sunjin.monitoring.dto.MachineStatus;
import com.sunjin.monitoring.dto.MetricColor;
import com.sunjin.monitoring.dto.PelletingLine;
import com.sunjin.monitoring.dto.PelletingSnapshot;
import com.sunjin.monitoring.dto.PelletingSummary;
import com.sunjin.monitoring.dto.ProcessGroup;
import com.sunjin.monitoring.dto.ProcessLine;
import com.sunjin.monitoring.dto.ProductionProgress;
import com.sunjin.monitoring.dto.QualitySummary;
import com.sunjin.monitoring.dto.SensorReading;
import com.sunjin.monitoring.dto.ThresholdSimulationMode;
import com.sunjin.monitoring.dto.TrendSeries;
import com.sunjin.monitoring.dto.UpdateMachineSimulationSettingsRequest;
import com.sunjin.monitoring.exception.NotFoundException;
import com.sunjin.monitoring.influx.InfluxTelemetryWriter;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Service
public class MonitoringService {

  private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("HH:mm");
  private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  private final SimulatorProperties simulatorProperties;
  private final InfluxTelemetryWriter influxTelemetryWriter;
  private final Random random = new Random();
  private final Map<String, SimulatedLineState> lines = new ConcurrentHashMap<>();
  private final Map<String, SimulatedMachineState> machines = new ConcurrentHashMap<>();
  private final AtomicReference<ProductionProgress> progress =
      new AtomicReference<>(new ProductionProgress(96, 120, 80));
  private final AtomicReference<QualitySummary> quality =
      new AtomicReference<>(new QualitySummary(75, 12.5, 12.5, List.of(
          new FailedBatch("14:35", "B-260515-02", "Pellet Mill Line 02", "Hardness Low")
      )));
  private final AtomicReference<List<Consumable>> consumables =
      new AtomicReference<>(List.of(
          new Consumable("Cutter Blade B", 8, ConsumableStatus.OUT),
          new Consumable("Steam Filter A", 18, ConsumableStatus.LOW)
      ));
  private final AtomicReference<List<ActivityAlert>> alerts =
      new AtomicReference<>(List.of(
          new ActivityAlert("14:35", "Pellet Line 02", "High temperature")
      ));
  private final Sinks.Many<DashboardTelemetryFrame> dashboardSink =
      Sinks.many().multicast().directBestEffort();
  private final Sinks.Many<PelletingSnapshot> pelletingSink =
      Sinks.many().multicast().directBestEffort();
  private final Sinks.Many<LineTelemetryFrame> lineSink =
      Sinks.many().multicast().directBestEffort();
  private final Sinks.Many<MachineSensorFrame> machineSink =
      Sinks.many().multicast().directBestEffort();
  private Disposable simulatorSubscription;

  public MonitoringService(SimulatorProperties simulatorProperties, InfluxTelemetryWriter influxTelemetryWriter) {
    this.simulatorProperties = simulatorProperties;
    this.influxTelemetryWriter = influxTelemetryWriter;
    seed();
  }

  @PostConstruct
  void start() {
    if (!simulatorProperties.enabled()) {
      return;
    }
    Duration interval = Optional.ofNullable(simulatorProperties.interval()).orElse(Duration.ofSeconds(1));
    simulatorSubscription = Flux.interval(Duration.ZERO, interval)
        .onBackpressureDrop()
        .subscribe(tick -> simulateTick());
  }

  @PreDestroy
  void stop() {
    if (simulatorSubscription != null) {
      simulatorSubscription.dispose();
    }
  }

  public DashboardSnapshot dashboardSnapshot() {
    return new DashboardSnapshot(
        progress.get(),
        processGroups(),
        quality.get(),
        consumables.get(),
        alerts.get()
    );
  }

  public PelletingSnapshot pelletingSnapshot() {
    List<PelletingLine> pelletingLines = lines.values().stream()
        .sorted(Comparator.comparing(line -> line.id))
        .map(this::toPelletingLine)
        .toList();
    return new PelletingSnapshot(summary(pelletingLines), pelletingLines);
  }

  public PelletingLine pelletingLine(String lineId) {
    SimulatedLineState line = Optional.ofNullable(lines.get(lineId))
        .orElseThrow(() -> new NotFoundException("Pelleting line not found"));
    return toPelletingLine(line);
  }

  public MachineSensorFrame machineFrame(String machineId) {
    SimulatedMachineState machine = Optional.ofNullable(machines.get(machineId))
        .orElseThrow(() -> new NotFoundException("Machine not found"));
    return toMachineFrame(machine, Instant.now().toString());
  }

  public LineTelemetryFrame lineFrame(String lineId) {
    SimulatedLineState line = Optional.ofNullable(lines.get(lineId))
        .orElseThrow(() -> new NotFoundException("Pelleting line not found"));
    return toLineFrame(line, Instant.now().toString());
  }

  public List<MachineSimulationSettings> machineSettings() {
    return machines.values().stream()
        .sorted(Comparator.comparing(machine -> machine.id))
        .map(this::toSettings)
        .toList();
  }

  public MachineSimulationSettings machineSettings(String machineId) {
    SimulatedMachineState machine = Optional.ofNullable(machines.get(machineId))
        .orElseThrow(() -> new NotFoundException("Machine not found"));
    return toSettings(machine);
  }

  public MachineSimulationSettings updateMachineSettings(
      String machineId,
      UpdateMachineSimulationSettingsRequest request
  ) {
    SimulatedMachineState machine = Optional.ofNullable(machines.get(machineId))
        .orElseThrow(() -> new NotFoundException("Machine not found"));

    if (request.sensorOff() != null) {
      machine.sensorOff = request.sensorOff();
    }
    if (request.thresholdMode() != null) {
      machine.thresholdMode = request.thresholdMode();
    }
    if (machine.sensorOff) {
      machine.thresholdMode = ThresholdSimulationMode.NORMAL;
    }
    return toSettings(machine);
  }

  public Flux<DashboardTelemetryFrame> dashboardUpdates() {
    return dashboardSink.asFlux();
  }

  public Flux<PelletingSnapshot> pelletingUpdates() {
    return pelletingSink.asFlux();
  }

  public Flux<MachineSensorFrame> machineUpdates(String machineId) {
    if (!machines.containsKey(machineId)) {
      throw new NotFoundException("Machine not found");
    }
    return machineSink.asFlux().filter(frame -> frame.machineId().equals(machineId));
  }

  public Flux<LineTelemetryFrame> lineUpdates(String lineId) {
    if (!lines.containsKey(lineId)) {
      throw new NotFoundException("Pelleting line not found");
    }
    return lineSink.asFlux().filter(frame -> frame.lineId().equals(lineId));
  }

  private void seed() {
    int windowSize = simulatorProperties.trendWindowSize() <= 0 ? 96 : simulatorProperties.trendWindowSize();
    SimulatedLineState line1 = line("pellet-mill-line-1", "Pellet Mill Line 1", windowSize, List.of(
        machine("steam-press-1", "Steam Press", MachineAsset.STEAM_PRESS, "pellet-mill-line-1", 61.4, 18.2, 72, 12, 24, 10, windowSize),
        machine("pellet-press-1", "Pellet Press", MachineAsset.PELLET_PRESS, "pellet-mill-line-1", 63.5, 20.4, 68, 12, 23, 11, windowSize),
        machine("cooler-1", "Cooler", MachineAsset.COOLER, "pellet-mill-line-1", 38.1, 11.9, 55, 8, 18, 6, windowSize)
    ));
    SimulatedLineState line2 = line("pellet-mill-line-2", "Pellet Mill Line 2", windowSize, List.of(
        machine("steam-press-2", "Steam Press", MachineAsset.STEAM_PRESS, "pellet-mill-line-2", 65.2, 19.7, 72, 12, 24, 10, windowSize),
        machine("pellet-press-2", "Pellet Press", MachineAsset.PELLET_PRESS, "pellet-mill-line-2", 87.2, 24.1, 68, 12, 23, 11, windowSize),
        machine("cooler-2", "Cooler", MachineAsset.COOLER, "pellet-mill-line-2", 44.8, 13.4, 55, 8, 18, 6, windowSize)
    ));
    SimulatedLineState line3 = line("pellet-mill-line-3", "Pellet Mill Line 3", windowSize, List.of(
        machine("steam-press-3", "Steam Press", MachineAsset.STEAM_PRESS, "pellet-mill-line-3", 58.0, 0.0, 72, 12, 24, 10, windowSize),
        machine("pellet-press-3", "Pellet Press", MachineAsset.PELLET_PRESS, "pellet-mill-line-3", 42.5, 0.0, 68, 12, 23, 11, windowSize),
        machine("cooler-3", "Cooler", MachineAsset.COOLER, "pellet-mill-line-3", 32.6, 0.0, 55, 8, 18, 6, windowSize)
    ));
    List.of(line1, line2, line3).forEach(line -> lines.put(line.id, line));
  }

  private SimulatedLineState line(String id, String name, int windowSize, List<SimulatedMachineState> machineStates) {
    machineStates.forEach(machine -> machines.put(machine.id, machine));
    return new SimulatedLineState(id, name, machineStates);
  }

  private SimulatedMachineState machine(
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
      int windowSize
  ) {
    return new SimulatedMachineState(
        id,
        name,
        asset,
        lineId,
        temperature,
        ampere,
        temperatureUpperLimit,
        temperatureLowerLimit,
        ampereUpperLimit,
        ampereLowerLimit,
        windowSize
    );
  }

  private void simulateTick() {
    String recordedAt = Instant.now().toString();
    lines.values().forEach(line -> {
      line.machines.forEach(this::moveMachine);
      LineTelemetryFrame lineFrame = toLineFrame(line, recordedAt);
      lineSink.tryEmitNext(lineFrame);
      lineFrame.machines().forEach(frame -> {
        machineSink.tryEmitNext(frame);
        influxTelemetryWriter.write(frame).subscribe();
      });
    });

    progress.updateAndGet(this::moveProgress);
    maybeAddAlert();
    DashboardTelemetryFrame dashboardFrame = new DashboardTelemetryFrame(
        progress.get(),
        processGroups(),
        quality.get(),
        consumables.get(),
        alerts.get(),
        recordedAt
    );
    dashboardSink.tryEmitNext(dashboardFrame);
    pelletingSink.tryEmitNext(pelletingSnapshot());
  }

  private void moveMachine(SimulatedMachineState machine) {
    if (machine.sensorOff) {
      machine.temperature = 0;
      machine.ampere = 0;
      machine.temperatureTrend.add(machine.temperature);
      machine.ampereTrend.add(machine.ampere);
      return;
    }

    if (machine.thresholdMode == ThresholdSimulationMode.UP) {
      machine.temperature = drift(machine.temperature, 0.8, machine.temperatureUpperLimit + 2, machine.temperatureUpperLimit + 18);
      machine.ampere = drift(machine.ampere, 0.4, machine.ampereUpperLimit + 1, machine.ampereUpperLimit + 5);
      machine.temperatureTrend.add(machine.temperature);
      machine.ampereTrend.add(machine.ampere);
      return;
    }

    if (machine.thresholdMode == ThresholdSimulationMode.DOWN) {
      machine.temperature = drift(machine.temperature, 0.8, Math.max(0, machine.temperatureLowerLimit - 8), machine.temperatureLowerLimit - 1);
      machine.ampere = drift(machine.ampere, 0.4, Math.max(0.1, machine.ampereLowerLimit - 4), machine.ampereLowerLimit - 0.5);
      machine.temperatureTrend.add(machine.temperature);
      machine.ampereTrend.add(machine.ampere);
      return;
    }

    if (machine.id.endsWith("-3")) {
      machine.temperature = 0;
      machine.ampere = 0;
    } else {
      double tempCeiling = machine.id.equals("pellet-press-2") ? machine.temperatureUpperLimit + 24 : machine.temperatureUpperLimit - 2;
      double ampCeiling = machine.id.equals("pellet-press-2") ? machine.ampereUpperLimit + 4 : machine.ampereUpperLimit - 1;
      machine.temperature = drift(machine.temperature, 1.2, machine.temperatureLowerLimit + 20, tempCeiling);
      machine.ampere = drift(machine.ampere, 0.7, machine.ampereLowerLimit + 4, ampCeiling);
    }
    machine.temperatureTrend.add(machine.temperature);
    machine.ampereTrend.add(machine.ampere);
  }

  private ProductionProgress moveProgress(ProductionProgress current) {
    double produced = current.producedTon() + 0.15 + random.nextDouble() * 0.25;
    if (produced >= current.targetTon()) {
      produced = 0;
    }
    return new ProductionProgress(round(produced), current.targetTon(), round(produced / current.targetTon() * 100));
  }

  private void maybeAddAlert() {
    if (random.nextDouble() > 0.08) {
      return;
    }
    List<ActivityAlert> next = new ArrayList<>(alerts.get());
    next.add(0, new ActivityAlert(
        LocalTime.now(DISPLAY_ZONE).format(SHORT_TIME),
        "Pellet Line 02",
        "Pellet press temperature above limit"
    ));
    alerts.set(next.stream().limit(5).toList());
  }

  private List<ProcessGroup> processGroups() {
    List<ProcessLine> processLines = lines.values().stream()
        .sorted(Comparator.comparing(line -> line.id))
        .map(line -> new ProcessLine(line.id, line.name, line.machines.size(), lineStatus(line)))
        .toList();
    MachineStatus status = aggregateStatus(processLines.stream().map(ProcessLine::status).toList());
    return List.of(
        new ProcessGroup("pelleting", "Pelleting", MachineAsset.PELLETING, status, processLines),
        new ProcessGroup("packing", "Packing", MachineAsset.PACKING, MachineStatus.RUNNING, List.of(
            new ProcessLine("packing-line-1", "Packing Line 1", 3, MachineStatus.RUNNING)
        )),
        new ProcessGroup("storage", "Storage", MachineAsset.STORAGE, MachineStatus.RUNNING, List.of(
            new ProcessLine("silo-1", "Silo 1", 2, MachineStatus.RUNNING)
        ))
    );
  }

  private PelletingLine toPelletingLine(SimulatedLineState line) {
    List<Machine> machineDtos = line.machines.stream().map(this::toMachine).toList();
    return new PelletingLine(line.id, line.name, aggregateStatus(machineDtos.stream().map(Machine::status).toList()), machineDtos);
  }

  private Machine toMachine(SimulatedMachineState machine) {
    MachineStatus status = machineStatus(machine);
    return new Machine(
        machine.id,
        machine.name,
        machine.asset,
        status,
        List.of(
            new MachineMetric("Temperature", round(machine.temperature), "°C", color(status, "Temperature")),
            new MachineMetric("Ampere", round(machine.ampere), "A", color(status, "Ampere"))
        ),
        new TrendSeries("°C", "Temperature", machine.temperatureUpperLimit, machine.temperatureLowerLimit, machine.temperatureTrend.values()),
        new TrendSeries("A", "Ampere", machine.ampereUpperLimit, machine.ampereLowerLimit, machine.ampereTrend.values())
    );
  }

  private MachineSensorFrame toMachineFrame(SimulatedMachineState machine, String recordedAt) {
    MachineStatus status = machineStatus(machine);
    return new MachineSensorFrame(machine.id, machine.lineId, status, List.of(
        new SensorReading(machine.id, "temp-main", "Temperature", round(machine.temperature), "°C", status,
            machine.temperatureUpperLimit, machine.temperatureLowerLimit, recordedAt),
        new SensorReading(machine.id, "amp-main", "Ampere", round(machine.ampere), "A", status,
            machine.ampereUpperLimit, machine.ampereLowerLimit, recordedAt)
    ), recordedAt);
  }

  private MachineSimulationSettings toSettings(SimulatedMachineState machine) {
    return new MachineSimulationSettings(
        machine.id,
        machine.name,
        machine.lineId,
        machine.sensorOff,
        machine.thresholdMode
    );
  }

  private LineTelemetryFrame toLineFrame(SimulatedLineState line, String recordedAt) {
    List<MachineSensorFrame> frames = line.machines.stream()
        .map(machine -> toMachineFrame(machine, recordedAt))
        .toList();
    return new LineTelemetryFrame(line.id, aggregateStatus(frames.stream().map(MachineSensorFrame::status).toList()), frames, recordedAt);
  }

  private PelletingSummary summary(List<PelletingLine> pelletingLines) {
    return new PelletingSummary(
        pelletingLines.stream().filter(line -> line.status() == MachineStatus.RUNNING).count(),
        pelletingLines.stream().filter(line -> line.status() == MachineStatus.WARNING).count(),
        pelletingLines.stream().filter(line -> line.status() == MachineStatus.STOPPED).count()
    );
  }

  private MachineStatus lineStatus(SimulatedLineState line) {
    return aggregateStatus(line.machines.stream().map(this::machineStatus).toList());
  }

  private MachineStatus machineStatus(SimulatedMachineState machine) {
    if (machine.sensorOff || machine.ampere == 0) {
      return MachineStatus.STOPPED;
    }
    if (machine.temperature > machine.temperatureUpperLimit
        || machine.temperature < machine.temperatureLowerLimit
        || machine.ampere > machine.ampereUpperLimit
        || machine.ampere < machine.ampereLowerLimit) {
      return MachineStatus.WARNING;
    }
    return MachineStatus.RUNNING;
  }

  private MachineStatus aggregateStatus(List<MachineStatus> statuses) {
    if (statuses.stream().anyMatch(status -> status == MachineStatus.WARNING)) {
      return MachineStatus.WARNING;
    }
    if (statuses.stream().allMatch(status -> status == MachineStatus.STOPPED)) {
      return MachineStatus.STOPPED;
    }
    return MachineStatus.RUNNING;
  }

  private MetricColor color(MachineStatus status, String label) {
    if (status == MachineStatus.STOPPED) {
      return MetricColor.RED;
    }
    if (status == MachineStatus.WARNING) {
      return MetricColor.RED;
    }
    if ("Ampere".equals(label)) {
      return MetricColor.BLUE;
    }
    return MetricColor.GREEN;
  }

  private double drift(double current, double step, double min, double max) {
    double next = current + (random.nextDouble() * step * 2) - step;
    if (next < min) {
      return min + random.nextDouble() * step;
    }
    if (next > max) {
      return max - random.nextDouble() * step;
    }
    return next;
  }

  private double round(double value) {
    return Math.round(value * 10.0) / 10.0;
  }
}
