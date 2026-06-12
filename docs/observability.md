# Observability

Distributed tracing for the RabbitMQ demo uses the **OpenTelemetry Java Agent** for automatic instrumentation and a local **OpenTelemetry Collector** to forward traces to **Grafana Cloud**.

## Architecture

```
curl / POST /packages
       │
       ▼
┌─────────────┐   W3C tracecontext    ┌─────────────┐   W3C tracecontext    ┌─────────────┐
│  service-a  │ ── in AMQP headers ─►│  RabbitMQ   │ ────────────────────► │  service-b  │
│  (Java OTel │                       │             │                       │  (Java OTel │
│   agent)    │                       └─────────────┘                       │   agent)    │
└──────┬──────┘                                                             └──────┬──────┘
       │ OTLP/HTTP :4318                                                            │ OTLP/HTTP :4318
       └──────────────────────────────┬─────────────────────────────────────────────┘
                                      ▼
                           ┌──────────────────────┐
                           │ OpenTelemetry        │
                           │ Collector            │
                           │ receivers: otlp      │
                           │ exporters: otlphttp  │
                           └──────────┬───────────┘
                                      │ OTLP/HTTP + auth
                                      ▼
                           ┌──────────────────────┐
                           │ Grafana Cloud        │
                           │ (Tempo traces)       │
                           └──────────────────────┘
```

## What gets traced automatically

The Java agent instruments without manual SDK wiring:

| Component | Typical span names |
|-----------|-------------------|
| HTTP (service-a) | `POST /packages` |
| Spring AMQP publish | RabbitMQ publish spans on `packages.queue` |
| Spring AMQP consume | RabbitMQ receive/process spans in service-b |

W3C `tracecontext` propagation is injected into RabbitMQ message headers by the agent and extracted on consume, linking service-a and service-b into one distributed trace.

Enable consumer receive telemetry so async messaging spans appear clearly:

```bash
OTEL_INSTRUMENTATION_MESSAGING_EXPERIMENTAL_RECEIVE_TELEMETRY_ENABLED=true
```

## Custom span attribute: `package.barcode`

A minimal application hook adds a readable business attribute to the active span:

- **service-a** — on the HTTP handler, publish path, and before send
- **service-b** — when the listener processes the message

Attribute key: **`package.barcode`**

Search for it in Grafana Cloud → Explore → Traces.

## Configuration

### Applications → Collector (local)

| Variable | Purpose |
|----------|---------|
| `OTEL_SERVICE_NAME` | `service-a` or `service-b` |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | Collector OTLP HTTP endpoint (default `http://localhost:4318`) |
| `OTEL_EXPORTER_OTLP_PROTOCOL` | `http/protobuf` |
| `OTEL_TRACES_EXPORTER` | `otlp` |
| `OTEL_METRICS_EXPORTER` | `none` (traces-only demo) |
| `OTEL_LOGS_EXPORTER` | `none` |
| `OTEL_PROPAGATORS` | `tracecontext,baggage` |

Applications do **not** send credentials to Grafana Cloud directly. They export to the local collector only.

### Collector → Grafana Cloud

Set in `.env` (see `otel.env.example`):

| Variable | Purpose |
|----------|---------|
| `GRAFANA_CLOUD_OTLP_ENDPOINT` | OTLP gateway URL from Grafana Cloud |
| `GRAFANA_CLOUD_OTLP_HEADERS` | Value for the `Authorization` header (e.g. `Basic <base64>`) |

Get these from **Grafana Cloud → Connections → OpenTelemetry**.

Collector config: [`collector/otel-collector-config.yaml`](../collector/otel-collector-config.yaml)

## Local run (Maven)

### 1. Configure Grafana Cloud

```bash
cp otel.env.example .env
# Edit .env with your Grafana Cloud OTLP endpoint and Authorization value
```

### 2. Start RabbitMQ

```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

### 3. Start OpenTelemetry Collector

```bash
cd collector
docker compose --env-file ../.env up
```

The collector listens on:

- **4317** — OTLP gRPC
- **4318** — OTLP HTTP (used by the Java agent in this demo)

### 4. Start services with the agent

The Maven build downloads the agent and attaches it during `spring-boot:run`.

```bash
# Terminal 1 — consumer
./scripts/run-with-otel.sh service-b

# Terminal 2 — producer
./scripts/run-with-otel.sh service-a
```

Or manually:

```bash
set -a && source .env && set +a
export OTEL_SERVICE_NAME=service-a
cd service-a && mvn spring-boot:run
```

### 5. Generate a trace

```bash
curl -s -X POST http://localhost:8080/packages \
  -H 'Content-Type: application/json' \
  -d '{"barcode":"PKG-TRACE-001","destination":"Warehouse-A","priority":5}'
```

### 6. View in Grafana Cloud

Open **Explore → Traces** and search by:

- Service name: `service-a` or `service-b`
- Span attribute: `package.barcode=PKG-TRACE-001`

You should see spans from both services linked in one trace.

## Docker services

Build and run with the agent baked into the image:

```bash
docker build -t service-a ./service-a
docker build -t service-b ./service-b

docker run --rm -e OTEL_SERVICE_NAME=service-a -e RABBITMQ_HOST=host.docker.internal service-a
docker run --rm -e OTEL_SERVICE_NAME=service-b -e RABBITMQ_HOST=host.docker.internal service-b
```

Images default `OTEL_EXPORTER_OTLP_ENDPOINT` to `http://host.docker.internal:4318` so they reach a collector on the host.

## Agent version and Maven integration

Both services pin:

- **Agent:** `opentelemetry-javaagent` 2.14.0 (copied to `target/opentelemetry-javaagent.jar`)
- **API:** `opentelemetry-api` 1.48.0 (for `Span.current()` barcode annotation only)

The Spring Boot Maven plugin attaches the agent automatically for `mvn spring-boot:run`. Logback log correlation is disabled via JVM flags because this demo exports traces only and newer JDKs (e.g. Java 26) can break Logback instrumentation.

## Troubleshooting

| Symptom | Check |
|---------|-------|
| No traces in Grafana | Collector logs (`docker compose logs`), `.env` credentials, endpoint region |
| Only service-a spans | service-b running with agent? RabbitMQ reachable? |
| Broken parent/child link | `OTEL_PROPAGATORS=tracecontext,baggage` set on **both** services |
| No consumer spans | `OTEL_INSTRUMENTATION_MESSAGING_EXPERIMENTAL_RECEIVE_TELEMETRY_ENABLED=true` |
| `NoSuchFieldError` on `LoggingEvent` | Java 26+ with OTel agent Logback hooks — already disabled in `pom.xml` JVM args; prefer Java 21 if issues persist |
| `NoClassDefFoundError: JsonMapper` on service-b | Ensure `spring-boot-starter-json` is in `service-b/pom.xml` |

To debug the collector locally, uncomment the `debug` exporter in `collector/otel-collector-config.yaml`.

## Out of scope (this session)

- Kubernetes / Helm deployment
- Grafana Alloy
- Metrics and logs pipelines
