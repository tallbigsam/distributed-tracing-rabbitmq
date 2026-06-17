# Distributed Tracing RabbitMQ Demo

A minimal two-service Java/Spring Boot application that demonstrates asynchronous messaging through RabbitMQ with **OpenTelemetry distributed tracing** exported to **Grafana Cloud** via an **OpenTelemetry Collector**:

```
service-a  -->  RabbitMQ  -->  service-b
     \            |              /
      `---- OTLP -> Collector -> Grafana Cloud
```

## Services

| Service   | Port | Role                                      |
|-----------|------|-------------------------------------------|
| service-a | 8080 | HTTP intake — accepts packages, publishes to RabbitMQ |
| service-b | 8081 | Consumer — processes package events from RabbitMQ   |

## Prerequisites

- Java 21 recommended (Java 26 works with the bundled OTel JVM flags; Docker images use Java 21)
- Maven 3.9+
- Docker (RabbitMQ, OpenTelemetry Collector)
- Grafana Cloud account with OTLP access

## Quick start (with tracing)

### 1. Configure Grafana Cloud

```bash
cp otel.env.example .env
# Edit .env — set GRAFANA_CLOUD_OTLP_ENDPOINT and GRAFANA_CLOUD_OTLP_HEADERS
# Get the creds from going to grafana vis -> you'll land on a homepage -> under account overview you should see "manage plan" under "your plan" click "manage plan", you'll then be sent to a white background management page, choose your stack name under the "Grafana Cloud" section, you'll see your managed data sources, choose "configure" under "OpenTelemetry", generate your environment values and edit in .env. 
```

### 2. Start RabbitMQ

```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

### 3. Start OpenTelemetry Collector

```bash
cd collector && docker compose --env-file ../.env up
```

### 4. Start service-b (consumer)

```bash
./scripts/run-with-otel.sh service-b
```

### 5. Start service-a (producer)

```bash
./scripts/run-with-otel.sh service-a
```

### 6. Submit a package

```bash
curl -s -X POST http://localhost:8080/packages \
  -H 'Content-Type: application/json' \
  -d '{"barcode":"PKG-001","destination":"Warehouse-A","priority":5}'
```

Expected flow:

1. **service-a** publishes the message (HTTP + RabbitMQ spans).
2. **service-b** consumes and logs the package fields.
3. Traces export to the collector and appear in **Grafana Cloud** with both services linked.
4. Span attribute **`package.barcode`** is set on relevant spans.

See [docs/observability.md](docs/observability.md) for full tracing details.

## Quick start (without tracing)

Omit the collector and OTEL env vars to run the app without instrumentation:

```bash
cd service-b && mvn spring-boot:run
cd service-a && mvn spring-boot:run
```

Note: `mvn spring-boot:run` still attaches the Java agent by default. To run without it, use `mvn spring-boot:run -Dspring-boot.run.jvmArguments=` (empty).

## Message flow

- **Exchange:** `packages.exchange` (direct)
- **Queue:** `packages.queue`
- **Routing key:** `package.created`

Both services declare the same topology on startup so the queue is ready before the first message.

## Docker

Build images (include OpenTelemetry Java agent):

```bash
docker build -t service-a ./service-a
docker build -t service-b ./service-b
```

Run with RabbitMQ and the collector reachable from the container (`host.docker.internal` on Docker Desktop):

```bash
docker run --rm -e OTEL_SERVICE_NAME=service-a -e RABBITMQ_HOST=host.docker.internal service-a
docker run --rm -e OTEL_SERVICE_NAME=service-b -e RABBITMQ_HOST=host.docker.internal service-b
```

## Project layout

```
distributed-tracing-rabbitmq-demo/
├── service-a/              # HTTP producer
├── service-b/              # RabbitMQ consumer
├── collector/              # OpenTelemetry Collector config + docker compose
├── scripts/                # run-with-otel.sh helper
├── docs/                   # Architecture and observability notes
├── otel.env.example        # OTEL + Grafana Cloud env template
└── README.md
```

## Documentation

- [docs/architecture.md](docs/architecture.md) — application design
- [docs/observability.md](docs/observability.md) — tracing, collector, Grafana Cloud

## Follow-up (out of scope)

- Kubernetes manifests and Helm charts
- Grafana Alloy
- Metrics and logs export
