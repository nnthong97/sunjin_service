# Sunjin Monitoring System

Spring Boot backend for the Sunjin Monitoring dashboard.

## Stack

- Java 17
- Spring Boot WebFlux
- Server-Sent Events for realtime dashboard telemetry
- InfluxDB Java client for simulated PLC sensor storage
- Ready to extend with MQTT and Redis later

## API

Base path: `/api/monitoring`

- `GET /dashboard`
- `GET /pelleting`
- `GET /pelleting/lines/{lineId}`
- `GET /health`
- `GET /settings/machines`
- `GET /settings/machines/{machineId}`
- `PATCH /settings/machines/{machineId}`
- `GET /stream/dashboard`
- `GET /stream/pelleting`
- `GET /stream/machines/{machineId}/sensors`
- `GET /stream/pelleting/lines/{lineId}`

The JSON contracts follow `/Users/nguyennhutthong/Workspace/development/sunjin_web/docs/api-service-integration-brief.md`.

## Local InfluxDB

Start InfluxDB:

```bash
docker compose up -d influxdb
```

Then run the API:

```bash
mvn spring-boot:run
```

The service defaults to port `3000`, matching the Angular proxy recommendation in the integration brief.

## Example Checks

```bash
curl http://localhost:3000/api/monitoring/dashboard
curl http://localhost:3000/api/monitoring/pelleting
curl http://localhost:3000/api/monitoring/pelleting/lines/pellet-mill-line-2
curl http://localhost:3000/api/monitoring/settings/machines
curl -X PATCH http://localhost:3000/api/monitoring/settings/machines/pellet-press-2 \
  -H 'Content-Type: application/json' \
  -d '{"sensorOff":false,"thresholdMode":"up"}'
curl -N http://localhost:3000/api/monitoring/stream/machines/pellet-press-2/sensors
```

If InfluxDB is unavailable, the simulator and API keep running and log write failures without dropping SSE clients.
