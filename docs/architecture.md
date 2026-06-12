# Architecture

## Overview

```
┌─────────────┐     POST /packages      ┌──────────────┐
│   Client    │ ──────────────────────► │   service-a  │
└─────────────┘                         │  (port 8080) │
                                        └──────┬───────┘
                                               │ RabbitTemplate
                                               ▼
                                        ┌──────────────┐
                                        │   RabbitMQ   │
                                        │ packages.*   │
                                        └──────┬───────┘
                                               │ @RabbitListener
                                               ▼
                                        ┌──────────────┐
                                        │   service-b  │
                                        │  (port 8081) │
                                        └──────────────┘
```

With observability enabled, both services export OTLP traces to a local OpenTelemetry Collector, which forwards to Grafana Cloud. W3C trace context propagates through RabbitMQ message headers automatically via the OpenTelemetry Java agent.

See [observability.md](observability.md) for the full tracing pipeline.

## service-a

- **PackageController** — `POST /packages` accepts JSON with `barcode`, `destination`, and `priority` (1–10).
- **PackagePublisher** — builds a `PackageMessage` and sends it via `RabbitTemplate.convertAndSend`.
- **RabbitMqConfig** — declares exchange, queue, binding, and JSON message converter.
- **PackageTracing** — adds `package.barcode` to the active span (minimal OTel API usage).

## service-b

- **PackageEventListener** — `@RabbitListener` on `packages.queue`; logs received fields.
- **RabbitMqConfig** — mirrors the same topology and JSON converter for deserialization.
- **PackageTracing** — adds `package.barcode` to the consumer span.

## Message payload

```json
{
  "barcode": "PKG-001",
  "destination": "Warehouse-A",
  "priority": 5,
  "createdAt": "2026-06-11T12:00:00Z"
}
```

`createdAt` is set by service-a at publish time.

## Design choices

- **Duplicate DTOs** — each service owns its `PackageMessage` record to keep services independently deployable; a shared library can be introduced later if needed.
- **Direct exchange** — simple point-to-point routing; easy to extend with additional routing keys or queues later.
- **Durable queue** — messages survive broker restarts during local development.
- **Agent-first tracing** — OpenTelemetry Java agent handles HTTP, Spring, and RabbitMQ instrumentation; application code only sets the business attribute `package.barcode`.
- **Collector in the middle** — services export to a local collector; Grafana Cloud credentials stay in collector config only.

## Extension points

- Add dead-letter queue and retry policy for failed processing.
- Export metrics and logs through the same collector.
- Deploy collector and services to Kubernetes (future session).
