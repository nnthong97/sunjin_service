# Monitoring Backend API Integration

This document describes the APIs required by the Sunjin Monitoring frontend.

The backend is implemented with Spring Boot WebFlux and exposes JSON snapshot APIs plus Server-Sent Events (SSE) streams for realtime telemetry. Current data comes from a PLC simulator and is written to InfluxDB. MQTT and Redis can be added later without changing the frontend-facing API contract.

## Base URL

Local backend:

```text
http://localhost:3000
```

API base path:

```text
/api/monitoring
```

Recommended Angular proxy:

```json
{
  "/api": {
    "target": "http://localhost:3000",
    "secure": false,
    "changeOrigin": true
  }
}
```

With the proxy enabled, frontend code should call relative URLs such as:

```text
/api/monitoring/dashboard
```

## Content Types

Snapshot APIs return JSON:

```text
Content-Type: application/json
```

Streaming APIs return SSE:

```text
Content-Type: text/event-stream
Cache-Control: no-cache
Connection: keep-alive
```

## Status Values

Machine and line statuses are always one of:

```ts
type MachineStatus = 'running' | 'warning' | 'stopped';
```

Machine assets are always one of:

```ts
type MachineAsset =
  | 'factory'
  | 'storage'
  | 'grinding'
  | 'coarse-mixing'
  | 'fine-mixing'
  | 'pelleting'
  | 'packing'
  | 'steam-press'
  | 'pellet-press'
  | 'cooler';
```

Metric colors are always one of:

```ts
type MetricColor = 'green' | 'blue' | 'red';
```

Consumable statuses are always one of:

```ts
type ConsumableStatus = 'low' | 'out';
```

## Snapshot APIs

Snapshot APIs provide the initial page state. The frontend should call these first, render the page, then connect to the matching stream for live updates.

### Get Dashboard Snapshot

```http
GET /api/monitoring/dashboard
```

Returns the complete dashboard state.

Request body: none.

Response: `200 OK`

```json
{
  "progress": {
    "producedTon": 96,
    "targetTon": 120,
    "currentPercent": 80
  },
  "processGroups": [
    {
      "id": "pelleting",
      "name": "Pelleting",
      "asset": "pelleting",
      "status": "warning",
      "lines": [
        {
          "id": "pellet-mill-line-2",
          "name": "Pellet Mill Line 2",
          "unitCount": 3,
          "status": "warning"
        }
      ]
    }
  ],
  "quality": {
    "pass": 75,
    "pending": 12.5,
    "failed": 12.5,
    "failedBatches": [
      {
        "time": "14:35",
        "code": "B-260515-02",
        "line": "Pellet Mill Line 02",
        "issue": "Hardness Low"
      }
    ]
  },
  "consumables": [
    {
      "name": "Cutter Blade B",
      "percent": 8,
      "status": "out"
    }
  ],
  "alerts": [
    {
      "time": "14:35",
      "source": "Pellet Line 02",
      "message": "High temperature"
    }
  ]
}
```

Frontend repository method:

```ts
getDashboardSnapshot(): Observable<DashboardSnapshot>
```

### Get Pelleting Snapshot

```http
GET /api/monitoring/pelleting
```

Returns pelleting summary counts and every pelleting line.

Request body: none.

Response: `200 OK`

```json
{
  "summary": {
    "running": 1,
    "warning": 1,
    "stopped": 1
  },
  "lines": [
    {
      "id": "pellet-mill-line-2",
      "name": "Pellet Mill Line 2",
      "status": "warning",
      "machines": [
        {
          "id": "pellet-press-2",
          "name": "Pellet Press",
          "asset": "pellet-press",
          "status": "warning",
          "metrics": [
            {
              "label": "Temperature",
              "value": 87.2,
              "unit": "°C",
              "color": "red"
            },
            {
              "label": "Ampere",
              "value": 24.1,
              "unit": "A",
              "color": "red"
            }
          ],
          "temperatureTrend": {
            "unit": "°C",
            "label": "Temperature",
            "upperLimit": 68,
            "lowerLimit": 12,
            "points": [54, 58.6, 62.8, 66.2]
          },
          "ampereTrend": {
            "unit": "A",
            "label": "Ampere",
            "upperLimit": 23,
            "lowerLimit": 11,
            "points": [22.6, 24, 25.1, 24.7]
          }
        }
      ]
    }
  ]
}
```

Frontend repository method:

```ts
getPelletingSnapshot(): Observable<PelletingSnapshot>
```

### Get Pelleting Line

```http
GET /api/monitoring/pelleting/lines/{lineId}
```

Returns one pelleting line by id.

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `lineId` | string | yes | Pelleting line id, for example `pellet-mill-line-2`. |

Request body: none.

Response: `200 OK`

```json
{
  "id": "pellet-mill-line-2",
  "name": "Pellet Mill Line 2",
  "status": "warning",
  "machines": [
    {
      "id": "pellet-press-2",
      "name": "Pellet Press",
      "asset": "pellet-press",
      "status": "warning",
      "metrics": [
        {
          "label": "Temperature",
          "value": 87.2,
          "unit": "°C",
          "color": "red"
        }
      ],
      "temperatureTrend": {
        "unit": "°C",
        "label": "Temperature",
        "upperLimit": 68,
        "lowerLimit": 12,
        "points": [54, 58.6, 62.8, 66.2]
      },
      "ampereTrend": {
        "unit": "A",
        "label": "Ampere",
        "upperLimit": 23,
        "lowerLimit": 11,
        "points": [22.6, 24, 25.1, 24.7]
      }
    }
  ]
}
```

Error response: `404 Not Found`

```json
{
  "message": "Pelleting line not found"
}
```

Frontend repository method:

```ts
getPelletingLine(lineId: string): Observable<PelletingLine | undefined>
```

### Get Backend Health

```http
GET /api/monitoring/health
```

Returns basic service health.

Request body: none.

Response: `200 OK`

```json
{
  "status": "ok",
  "version": "0.0.1-SNAPSHOT",
  "dataSource": "simulator+influxdb"
}
```

## Simulator Settings APIs

Settings APIs support a frontend settings screen for controlling simulated PLC behavior.

Use these controls to simulate:

- A machine sensor being off.
- A machine crossing the upper threshold.
- A machine crossing the lower threshold.
- A machine returning to normal simulated behavior.

Threshold modes:

```ts
type ThresholdSimulationMode = 'normal' | 'up' | 'down';
```

When `sensorOff` is `true`, the machine emits zero sensor values and its status becomes `stopped`.

When `thresholdMode` is `up`, the simulator drives temperature and ampere above their upper limits and the machine status becomes `warning`.

When `thresholdMode` is `down`, the simulator drives temperature and ampere below their lower limits and the machine status becomes `warning`.

When `thresholdMode` is `normal`, the simulator returns to automatic PLC-like drift.

### List Machine Settings

```http
GET /api/monitoring/settings/machines
```

Returns runtime simulator settings for every machine.

Request body: none.

Response: `200 OK`

```json
[
  {
    "machineId": "pellet-press-2",
    "machineName": "Pellet Press",
    "lineId": "pellet-mill-line-2",
    "sensorOff": false,
    "thresholdMode": "normal"
  }
]
```

### Get Machine Settings

```http
GET /api/monitoring/settings/machines/{machineId}
```

Returns runtime simulator settings for one machine.

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `machineId` | string | yes | Machine id, for example `pellet-press-2`. |

Request body: none.

Response: `200 OK`

```json
{
  "machineId": "pellet-press-2",
  "machineName": "Pellet Press",
  "lineId": "pellet-mill-line-2",
  "sensorOff": false,
  "thresholdMode": "normal"
}
```

Error response: `404 Not Found`

```json
{
  "message": "Machine not found"
}
```

### Update Machine Settings

```http
PATCH /api/monitoring/settings/machines/{machineId}
```

Updates runtime simulator settings for one machine.

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `machineId` | string | yes | Machine id, for example `pellet-press-2`. |

Request body:

```json
{
  "sensorOff": false,
  "thresholdMode": "up"
}
```

All request properties are optional. Send only the changed value if the UI updates one toggle at a time.

Examples:

Turn sensor off:

```json
{
  "sensorOff": true
}
```

Turn sensor back on:

```json
{
  "sensorOff": false
}
```

Force upper threshold crossing:

```json
{
  "thresholdMode": "up"
}
```

Force lower threshold crossing:

```json
{
  "thresholdMode": "down"
}
```

Return to normal simulation:

```json
{
  "thresholdMode": "normal"
}
```

Response: `200 OK`

```json
{
  "machineId": "pellet-press-2",
  "machineName": "Pellet Press",
  "lineId": "pellet-mill-line-2",
  "sensorOff": false,
  "thresholdMode": "up"
}
```

Important behavior:

1. If `sensorOff` is set to `true`, the backend automatically resets `thresholdMode` to `normal`.
2. If `thresholdMode` is `up` or `down`, the live sensor stream updates on the next simulator tick.
3. Settings are currently runtime-only and reset when the backend restarts.

Error response: `404 Not Found`

```json
{
  "message": "Machine not found"
}
```

## Streaming APIs

Streaming APIs use Server-Sent Events. They are read-only and suitable for dashboard telemetry.

The frontend should:

1. Load the matching snapshot endpoint first.
2. Open the SSE stream after initial rendering.
3. Listen only to the documented event names.
4. Close the `EventSource` when the component is destroyed.
5. Keep chart arrays bounded, for example the latest `96` points.

### Stream Dashboard Updates

```http
GET /api/monitoring/stream/dashboard
```

Emits dashboard-level updates.

Request body: none.

Events:

| Event | Payload |
| --- | --- |
| `dashboard.snapshot` | Complete `DashboardSnapshot`. Emitted immediately after connection. |
| `dashboard.update` | `DashboardTelemetryFrame`. Emitted when simulated PLC data changes. |
| `heartbeat` | Keep-alive payload. |

Example event:

```text
event: dashboard.update
data: {"progress":{"producedTon":97.5,"targetTon":120,"currentPercent":81.3},"recordedAt":"2026-06-05T09:15:30.000Z"}
```

Frontend method suggestion:

```ts
dashboard(): Observable<DashboardSnapshot | DashboardTelemetryFrame>
```

### Stream Pelleting Updates

```http
GET /api/monitoring/stream/pelleting
```

Emits pelleting overview updates.

Request body: none.

Events:

| Event | Payload |
| --- | --- |
| `pelleting.snapshot` | Complete `PelletingSnapshot`. Emitted immediately after connection. |
| `pelleting.update` | Complete `PelletingSnapshot`. Emitted when line status or machine metrics change. |
| `heartbeat` | Keep-alive payload. |

Example event:

```text
event: pelleting.update
data: {"summary":{"running":1,"warning":1,"stopped":1},"lines":[{"id":"pellet-mill-line-2","name":"Pellet Mill Line 2","status":"warning","machines":[]}]}
```

Frontend method suggestion:

```ts
pelleting(): Observable<PelletingSnapshot>
```

### Stream Machine Sensors

```http
GET /api/monitoring/stream/machines/{machineId}/sensors
```

Emits realtime readings for one machine.

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `machineId` | string | yes | Machine id, for example `pellet-press-2`. |

Request body: none.

Events:

| Event | Payload |
| --- | --- |
| `machine.sensors` | `MachineSensorFrame`. Emitted immediately and then on every simulator tick. |
| `heartbeat` | Keep-alive payload. |

Example event:

```text
event: machine.sensors
data: {"machineId":"pellet-press-2","lineId":"pellet-mill-line-2","status":"warning","readings":[{"machineId":"pellet-press-2","sensorId":"temp-main","label":"Temperature","value":87.2,"unit":"°C","status":"warning","upperLimit":68,"lowerLimit":12,"recordedAt":"2026-06-05T09:15:30.000Z"},{"machineId":"pellet-press-2","sensorId":"amp-main","label":"Ampere","value":24.1,"unit":"A","status":"warning","upperLimit":23,"lowerLimit":11,"recordedAt":"2026-06-05T09:15:30.000Z"}],"recordedAt":"2026-06-05T09:15:30.000Z"}
```

Error response before stream starts: `404 Not Found`

```json
{
  "message": "Machine not found"
}
```

Frontend method suggestion:

```ts
machineSensors(machineId: string): Observable<MachineSensorFrame>
```

### Stream Pelleting Line Telemetry

```http
GET /api/monitoring/stream/pelleting/lines/{lineId}
```

Emits telemetry for every machine in one pelleting line.

Path parameters:

| Name | Type | Required | Description |
| --- | --- | --- | --- |
| `lineId` | string | yes | Pelleting line id, for example `pellet-mill-line-2`. |

Request body: none.

Events:

| Event | Payload |
| --- | --- |
| `line.telemetry` | `LineTelemetryFrame`. Emitted immediately and then on every simulator tick. |
| `heartbeat` | Keep-alive payload. |

Example event:

```text
event: line.telemetry
data: {"lineId":"pellet-mill-line-2","status":"warning","machines":[{"machineId":"pellet-press-2","lineId":"pellet-mill-line-2","status":"warning","readings":[{"machineId":"pellet-press-2","sensorId":"temp-main","label":"Temperature","value":87.2,"unit":"°C","status":"warning","upperLimit":68,"lowerLimit":12,"recordedAt":"2026-06-05T09:15:30.000Z"}],"recordedAt":"2026-06-05T09:15:30.000Z"}],"recordedAt":"2026-06-05T09:15:30.000Z"}
```

Error response before stream starts: `404 Not Found`

```json
{
  "message": "Pelleting line not found"
}
```

Frontend method suggestion:

```ts
pelletingLine(lineId: string): Observable<LineTelemetryFrame>
```

## Data Contracts

Use these TypeScript shapes on the frontend.

```ts
export interface ProductionProgress {
  producedTon: number;
  targetTon: number;
  currentPercent: number;
}

export interface ProcessLine {
  id: string;
  name: string;
  unitCount: number;
  status: MachineStatus;
}

export interface ProcessGroup {
  id: string;
  name: string;
  asset: MachineAsset;
  status: MachineStatus;
  lines: ProcessLine[];
}

export interface MachineMetric {
  label: string;
  value: number;
  unit: string;
  color: MetricColor;
}

export interface TrendSeries {
  unit: string;
  label: string;
  upperLimit: number;
  lowerLimit: number;
  points: number[];
}

export interface Machine {
  id: string;
  name: string;
  asset: MachineAsset;
  status: MachineStatus;
  metrics: MachineMetric[];
  temperatureTrend: TrendSeries;
  ampereTrend: TrendSeries;
}

export interface PelletingLine {
  id: string;
  name: string;
  status: MachineStatus;
  machines: Machine[];
}

export interface SensorReading {
  machineId: string;
  sensorId: string;
  label: string;
  value: number;
  unit: string;
  status: MachineStatus;
  upperLimit?: number;
  lowerLimit?: number;
  recordedAt: string;
}

export interface MachineSensorFrame {
  machineId: string;
  lineId: string;
  status: MachineStatus;
  readings: SensorReading[];
  recordedAt: string;
}

export interface LineTelemetryFrame {
  lineId: string;
  status: MachineStatus;
  machines: MachineSensorFrame[];
  recordedAt: string;
}

export interface DashboardTelemetryFrame {
  progress?: ProductionProgress;
  processGroups?: ProcessGroup[];
  quality?: QualitySummary;
  consumables?: Consumable[];
  alerts?: ActivityAlert[];
  recordedAt: string;
}

export interface QualitySummary {
  pass: number;
  pending: number;
  failed: number;
  failedBatches: FailedBatch[];
}

export interface FailedBatch {
  time: string;
  code: string;
  line: string;
  issue: string;
}

export interface Consumable {
  name: string;
  percent: number;
  status: ConsumableStatus;
}

export interface ActivityAlert {
  time: string;
  source: string;
  message: string;
}

export interface DashboardSnapshot {
  progress: ProductionProgress;
  processGroups: ProcessGroup[];
  quality: QualitySummary;
  consumables: Consumable[];
  alerts: ActivityAlert[];
}

export interface PelletingSnapshot {
  summary: {
    running: number;
    warning: number;
    stopped: number;
  };
  lines: PelletingLine[];
}
```

## Angular Repository Adapter

The frontend infrastructure repository should call the snapshot endpoints.

```ts
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  DashboardSnapshot,
  MonitoringRepository,
  PelletingLine,
  PelletingSnapshot
} from '@sunjin/monitoring/domain';
import { Observable } from 'rxjs';

@Injectable()
export class ApiMonitoringRepository extends MonitoringRepository {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/monitoring';

  override getDashboardSnapshot(): Observable<DashboardSnapshot> {
    return this.http.get<DashboardSnapshot>(`${this.baseUrl}/dashboard`);
  }

  override getPelletingSnapshot(): Observable<PelletingSnapshot> {
    return this.http.get<PelletingSnapshot>(`${this.baseUrl}/pelleting`);
  }

  override getPelletingLine(lineId: string): Observable<PelletingLine | undefined> {
    return this.http.get<PelletingLine>(
      `${this.baseUrl}/pelleting/lines/${encodeURIComponent(lineId)}`
    );
  }
}
```

Angular must provide `HttpClient`:

```ts
import { provideHttpClient } from '@angular/common/http';

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(),
    provideMonitoringInfrastructure()
  ]
};
```

## Angular SSE Service

Use `EventSource` for SSE streams.

```ts
import { Injectable, NgZone, inject } from '@angular/core';
import {
  DashboardSnapshot,
  DashboardTelemetryFrame,
  LineTelemetryFrame,
  MachineSensorFrame,
  PelletingSnapshot
} from '@sunjin/monitoring/domain';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class MonitoringStreamService {
  private readonly zone = inject(NgZone);
  private readonly baseUrl = '/api/monitoring/stream';

  dashboard(): Observable<DashboardSnapshot | DashboardTelemetryFrame> {
    return this.listen<DashboardSnapshot | DashboardTelemetryFrame>(
      `${this.baseUrl}/dashboard`,
      ['dashboard.snapshot', 'dashboard.update']
    );
  }

  pelleting(): Observable<PelletingSnapshot> {
    return this.listen<PelletingSnapshot>(
      `${this.baseUrl}/pelleting`,
      ['pelleting.snapshot', 'pelleting.update']
    );
  }

  machineSensors(machineId: string): Observable<MachineSensorFrame> {
    return this.listen<MachineSensorFrame>(
      `${this.baseUrl}/machines/${encodeURIComponent(machineId)}/sensors`,
      ['machine.sensors']
    );
  }

  pelletingLine(lineId: string): Observable<LineTelemetryFrame> {
    return this.listen<LineTelemetryFrame>(
      `${this.baseUrl}/pelleting/lines/${encodeURIComponent(lineId)}`,
      ['line.telemetry']
    );
  }

  private listen<T>(url: string, eventNames: string[]): Observable<T> {
    return new Observable<T>((subscriber) => {
      const source = new EventSource(url);

      const onMessage = (event: MessageEvent<string>) => {
        this.zone.run(() => subscriber.next(JSON.parse(event.data) as T));
      };

      const onError = (event: Event) => {
        this.zone.run(() => subscriber.error(event));
      };

      eventNames.forEach((eventName) => source.addEventListener(eventName, onMessage));
      source.addEventListener('error', onError);

      return () => {
        eventNames.forEach((eventName) => source.removeEventListener(eventName, onMessage));
        source.removeEventListener('error', onError);
        source.close();
      };
    });
  }
}
```

## Frontend Integration Flow

Dashboard page:

1. Call `GET /api/monitoring/dashboard`.
2. Render `DashboardSnapshot`.
3. Open `GET /api/monitoring/stream/dashboard`.
4. Apply `dashboard.update` payloads to the existing dashboard state.
5. Close the stream on component destroy.

Pelleting overview page:

1. Call `GET /api/monitoring/pelleting`.
2. Render summary and lines.
3. Open `GET /api/monitoring/stream/pelleting`.
4. Replace or merge `PelletingSnapshot` updates.
5. Close the stream on component destroy.

Pelleting line detail page:

1. Call `GET /api/monitoring/pelleting/lines/{lineId}`.
2. Render line machines and trends.
3. Open `GET /api/monitoring/stream/pelleting/lines/{lineId}`.
4. Append sensor values to trend arrays and trim arrays to a stable max length.
5. Close the stream on component destroy.

Machine sensor widgets:

1. Open `GET /api/monitoring/stream/machines/{machineId}/sensors`.
2. Read `temp-main` and `amp-main` readings.
3. Update displayed values and chart points.
4. Close the stream when the widget is destroyed.

## Error Handling

| Scenario | HTTP status | Response |
| --- | --- | --- |
| Unknown line id | `404` | `{ "message": "Pelleting line not found" }` |
| Unknown machine id | `404` | `{ "message": "Machine not found" }` |
| Dashboard unavailable | `503` planned | `{ "message": "Dashboard data unavailable" }` |
| Pelleting unavailable | `503` planned | `{ "message": "Pelleting data unavailable" }` |
| Invalid upstream payload | `502` planned | `{ "message": "Invalid upstream monitoring data" }` |
| Stream source unavailable | `503` planned | `{ "message": "Monitoring stream unavailable" }` |

For SSE, `404` errors are returned before the stream starts when the machine or line id is invalid.

## Data Rules

1. `PelletingSnapshot.summary` is derived from `lines[].status`.
2. Realtime payloads include ISO-8601 `recordedAt`.
3. Dashboard display times stay short, such as `14:35`.
4. Trend arrays should stay bounded on the frontend. Use `96` points unless the UI needs a different window.
5. Percent values are numeric values from `0` to `100`.
6. Frontend code should ignore `heartbeat` events for state updates.
7. The current simulator emits updates every `1s`.
8. Heartbeats are emitted every `15s`.

## Local Verification

Start InfluxDB:

```bash
docker compose up -d influxdb
```

Start the backend:

```bash
mvn spring-boot:run
```

Test snapshots:

```bash
curl http://localhost:3000/api/monitoring/dashboard
curl http://localhost:3000/api/monitoring/pelleting
curl http://localhost:3000/api/monitoring/pelleting/lines/pellet-mill-line-2
```

Test streams:

```bash
curl -N http://localhost:3000/api/monitoring/stream/dashboard
curl -N http://localhost:3000/api/monitoring/stream/pelleting
curl -N http://localhost:3000/api/monitoring/stream/machines/pellet-press-2/sensors
curl -N http://localhost:3000/api/monitoring/stream/pelleting/lines/pellet-mill-line-2
```

Test errors:

```bash
curl -i http://localhost:3000/api/monitoring/pelleting/lines/unknown-line
curl -i http://localhost:3000/api/monitoring/stream/machines/unknown-machine/sensors
```

## Future Expansion Notes

MQTT can be added as an upstream telemetry source by publishing PLC messages into the same internal service state currently updated by the simulator.

Redis can be added for:

- Latest-value cache by machine id.
- Pub/sub fan-out across multiple backend instances.
- Short-lived stream/session coordination.

InfluxDB should remain the time-series storage for historical telemetry and analytics.
