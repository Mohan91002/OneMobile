# OneMobile — Architectural Blueprint

**Author role:** Principal Enterprise Java Architect (Telecom)
**Version:** 1.0
**Scope:** Reference architecture and system design for the OneMobile Order Management platform.

---

## Table of contents

1. [Context & goals](#1-context--goals)
2. [Architecture principles](#2-architecture-principles)
3. [C4 — system context & containers](#3-c4--system-context--containers)
4. [Domain-Driven Design — bounded contexts](#4-domain-driven-design--bounded-contexts)
5. [Core architecture & framework](#5-core-architecture--framework)
6. [Database & data management](#6-database--data-management)
7. [Saga (orchestration) — the order placement flow](#7-saga-orchestration--the-order-placement-flow)
8. [Transactional Outbox — reliable event publishing](#8-transactional-outbox--reliable-event-publishing)
9. [Asynchronous communication & event schemas](#9-asynchronous-communication--event-schemas)
10. [Security & identity](#10-security--identity)
11. [Resiliency & fault tolerance](#11-resiliency--fault-tolerance)
12. [Observability & monitoring](#12-observability--monitoring)
13. [CI/CD & deployment](#13-cicd--deployment)
14. [Non-functional targets & capacity](#14-non-functional-targets--capacity)
15. [Production hardening checklist](#15-production-hardening-checklist)

---

## 1. Context & goals

OneMobile is the order-management backbone of a multi-brand device retailer (Apple, Samsung,
Google, Xiaomi …). It must:

- Accept and fulfil device orders across web/mobile channels at telecom scale (Black-Friday spikes).
- Guarantee **eventual consistency** across order, payment and inventory without 2-phase commit.
- Never lose an order or double-charge a customer — **exactly-once *effect*** on money.
- Be independently deployable per team (Conway-aligned), observable, and secure by default.

### Key quality attributes (ranked)

1. **Correctness of money movement** (no lost/duplicate charges).
2. **Availability** of order intake (accept orders even if downstream is degraded).
3. **Scalability** (horizontal, stateless services).
4. **Observability** (trace every order end-to-end).
5. **Security** (zero-trust, least privilege).

---

## 2. Architecture principles

| # | Principle | Consequence in OneMobile |
|---|-----------|--------------------------|
| 1 | **Database per service** | No shared schemas; integration only via APIs/events. |
| 2 | **Async first** | Cross-service workflows use Kafka events, not synchronous chains. |
| 3 | **Smart endpoints, dumb pipes** | Kafka carries plain events; logic lives in services. |
| 4 | **No distributed transactions** | Use **Saga** for consistency, **Outbox** for atomic publish. |
| 5 | **Idempotency everywhere** | Every consumer + write API is idempotent (dedup keys). |
| 6 | **Stateless services** | State in datastores; any instance can serve any request. |
| 7 | **Zero-trust** | Every hop authenticated; JWT validated at edge *and* services. |
| 8 | **Design for failure** | Circuit breakers, retries, DLQs, bulkheads, timeouts. |
| 9 | **Contracts are king** | Versioned event schemas (Avro) + OpenAPI; backward compatible. |
| 10 | **Observability is a feature** | Trace/metric/log correlation on every request. |

---

## 3. C4 — system context & containers

### 3.1 System context

```mermaid
graph TB
    customer([Customer<br/>web & mobile app])
    csr([CSR / Ops<br/>back-office])
    subgraph OneMobile[OneMobile Platform]
      gw[API Gateway]
    end
    psp([Payment Service Provider<br/>Stripe / Adyen])
    kc([Keycloak<br/>OIDC Identity Provider])

    customer -->|HTTPS + JWT| gw
    csr -->|HTTPS + JWT| gw
    gw -->|OIDC discovery / JWKS| kc
    OneMobile -->|tokenised charge| psp
```

### 3.2 Container diagram

```mermaid
graph TB
    subgraph edge[Edge]
      GW[API Gateway<br/>Spring Cloud Gateway<br/>:8080]
    end

    subgraph platform[Platform services]
      EUR[Discovery Server<br/>Eureka :8761]
      US[User / Auth Service<br/>:8081]
      OS[Order Service<br/>+ Saga Orchestrator<br/>:8082]
      PS[Payment Service<br/>:8083]
    end

    subgraph data[Datastores]
      MG[(MongoDB<br/>user profiles)]
      PG1[(PostgreSQL<br/>orders + outbox)]
      PG2[(PostgreSQL<br/>payments + outbox)]
      RD[(Redis<br/>rate-limit + cache)]
    end

    subgraph bus[Event backbone]
      K[[Apache Kafka]]
    end

    KC[Keycloak :8180]

    GW --> US
    GW --> OS
    GW --> PS
    GW -. rate-limit .-> RD
    GW -. JWKS .-> KC

    US --> MG
    US -. cache .-> RD
    OS --> PG1
    PS --> PG2

    OS <-->|OrderCreated / PaymentResult / InventoryReserved| K
    PS <-->|PaymentProcessed / PaymentFailed| K

    GW & US & OS & PS -. register .-> EUR
```

> Rendered copies live in [`docs/diagrams/`](diagrams/).

---

## 4. Domain-Driven Design — bounded contexts

Three bounded contexts, each owned by one team and one service. Integration is via
**published-language events** (Kafka) and **open-host-service** REST APIs.

### 4.1 Context map

```mermaid
graph LR
    subgraph Identity[Identity & Access Context]
      U[User / Profile / Role]
    end
    subgraph Ordering[Ordering Context]
      O[Order Aggregate<br/>OrderLine / SagaState]
    end
    subgraph Payment[Payment Context]
      P[Payment Aggregate<br/>Transaction / Refund]
    end

    Ordering -- "customer-supplier<br/>(OrderCreated)" --> Payment
    Identity -- "conformist<br/>(JWT claims / user headers)" --> Ordering
    Identity -- "conformist" --> Payment
```

### 4.2 Ubiquitous language (selected)

| Term | Meaning |
|------|---------|
| **Order** | Aggregate root; a customer's intent to buy one or more devices. |
| **OrderLine** | SKU + brand + quantity + unit price within an Order. |
| **Order status** | `CREATED → PAYMENT_PENDING → CONFIRMED` / `CANCELLED` / `FAILED`. |
| **Payment** | Aggregate root; an attempt to charge for an Order. |
| **Saga** | Long-running order-placement transaction, orchestrated by Order Service. |
| **Reservation** | A hold on inventory for an order line (compensatable). |

### 4.3 Package structure (hexagonal / ports-and-adapters per service)

```
com.onemobile.order
├── OrderServiceApplication.java
├── api            # inbound adapters: REST controllers, request/response DTOs
├── application    # use-cases / application services, Saga orchestrator, ports
│   ├── port.in    # command interfaces (PlaceOrderUseCase)
│   └── port.out   # SPI: repositories, event publisher, payment gateway
├── domain         # pure model: Order aggregate, value objects, domain events, invariants
├── infrastructure # outbound adapters: JPA, Kafka, Outbox, Resilience4j clients
│   ├── persistence
│   ├── messaging
│   └── config
└── shared         # mappers, exceptions
```

The domain layer has **no Spring/JPA/Kafka imports** — it is plain Java 21 (records, sealed
types). Frameworks live only in `infrastructure` and `api`.

---

## 5. Core architecture & framework

### 5.1 Stack

| Concern | Choice | Notes |
|---|---|---|
| Language | **Java 21** | Records, sealed interfaces, pattern matching, virtual threads. |
| Framework | **Spring Boot 3.3.x** | Jakarta EE 10 baseline. |
| Cloud | **Spring Cloud 2023.0.x** | Gateway, Eureka, LoadBalancer, Config. |
| Edge | **Spring Cloud Gateway** (reactive) | Routing, rate-limit, SSL termination, JWT. |
| Discovery | **Netflix Eureka** | Consul is a drop-in alternative (see §5.4). |
| Resilience | **Resilience4j 2.x** | CB, retry, rate-limiter, bulkhead, time-limiter. |
| Messaging | **Spring for Apache Kafka** | Producers/consumers, error handlers, DLQ. |
| Persistence | Spring Data **JPA** (PG) / **Mongo** / **Redis** | DB-per-service. |
| Migrations | **Flyway** | Versioned SQL for the relational services. |
| Docs | **springdoc-openapi** | Swagger UI per service. |

### 5.2 API Gateway responsibilities

- **Routing** — path-based routes to services via Eureka (`lb://ORDER-SERVICE`).
- **SSL / TLS termination** — HTTPS at the edge; mTLS optional service-to-service.
- **Rate limiting** — `RequestRateLimiter` backed by **Redis** (token-bucket), keyed per user/API-key.
- **AuthN** — validates the JWT (signature via Keycloak JWKS, `iss`/`aud`/`exp` claims).
- **Context propagation** — strips inbound identity headers, then injects trusted
  `X-User-Id`, `X-User-Roles`, `X-Tenant-Id`, and a `traceparent` for downstream services.
- **Cross-cutting** — CORS, request-size limits, correlation-id, per-route circuit breaker.

Sample route table (`api-gateway/src/main/resources/application.yml`):

```yaml
spring.cloud.gateway.routes:
  - id: order-service
    uri: lb://ORDER-SERVICE
    predicates: [ Path=/api/v1/orders/** ]
    filters:
      - name: RequestRateLimiter
        args:
          redis-rate-limiter.replenishRate: 50
          redis-rate-limiter.burstCapacity: 100
          key-resolver: "#{@userKeyResolver}"
      - name: CircuitBreaker
        args: { name: orderCB, fallbackUri: forward:/fallback/orders }
```

### 5.3 Service discovery

Every service registers with Eureka (`discovery-server:8761`). The gateway and inter-service
callers use client-side load balancing (`lb://`) through Spring Cloud LoadBalancer. Health of
each instance is reported via Actuator; Eureka evicts unhealthy instances.

### 5.4 Consul alternative

Swap `spring-cloud-starter-netflix-eureka-client` for `spring-cloud-starter-consul-discovery`
and point `spring.cloud.consul.host/port` at the Consul agent. Application code (`lb://…`) is
unchanged — discovery is abstracted behind `DiscoveryClient`.

---

## 6. Database & data management

### 6.1 Database-per-service

| Service | Store | Why |
|---|---|---|
| user-service | **MongoDB** | Flexible, document-shaped profiles & addresses; schema evolves fast. |
| order-service | **PostgreSQL** | Strong transactional integrity for the Order aggregate + Outbox + Saga state. |
| payment-service | **PostgreSQL** | ACID for money; ledger-style transaction rows + Outbox. |
| gateway / user cache | **Redis** | Token-bucket rate-limit counters; hot profile cache. |

No service reads another service's database. All cross-context data is obtained via API calls
(for queries) or events (for state propagation).

### 6.2 Consistency model

- **Within an aggregate** → strong consistency (single DB transaction).
- **Across services** → **eventual consistency** via the Saga + events.
- **Read models** → services keep local projections of data they need (e.g. Order stores a
  denormalised customer snapshot captured at order time).

### 6.3 Schema management

Relational services use **Flyway** (`db/migration/V1__init.sql`). MongoDB uses code-first
document mapping with `@Indexed` fields and an index-init runner.

---

## 7. Saga (orchestration) — the order placement flow

Order Service is the **orchestrator**. It owns a `SagaInstance` row per order and drives the
workflow by issuing commands (as events) and reacting to reply events. This centralises the
business process and makes it debuggable (one place shows saga state).

### 7.1 Happy path

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant OS as Order Service (Orchestrator)
    participant K as Kafka
    participant PS as Payment Service
    participant INV as Inventory (within Order ctx)

    C->>OS: POST /orders
    OS->>OS: persist Order(CREATED) + Outbox(OrderCreated)  [1 TX]
    OS-->>C: 202 Accepted {orderId, status: PAYMENT_PENDING}
    Note over OS,K: Outbox relay publishes OrderCreated
    OS->>K: OrderCreated
    OS->>INV: reserve stock (local)
    INV-->>OS: InventoryReserved
    OS->>K: ProcessPayment (command)
    K->>PS: ProcessPayment
    PS->>PS: charge PSP + persist Payment + Outbox  [1 TX]
    PS->>K: PaymentProcessed
    K->>OS: PaymentProcessed
    OS->>OS: Order -> CONFIRMED (saga complete)
```

### 7.2 Failure & compensation

```mermaid
sequenceDiagram
    autonumber
    participant OS as Order Service (Orchestrator)
    participant K as Kafka
    participant PS as Payment Service

    OS->>K: ProcessPayment
    K->>PS: ProcessPayment
    PS->>PS: charge fails (declined / PSP down)
    PS->>K: PaymentFailed{reason}
    K->>OS: PaymentFailed
    OS->>OS: run compensations:<br/>release inventory reservation
    OS->>OS: Order -> CANCELLED(reason)
```

### 7.3 State machine

```
CREATED ─▶ INVENTORY_RESERVED ─▶ PAYMENT_PENDING ─▶ CONFIRMED
   │                │                    │
   │                │                    └─(PaymentFailed)─▶ COMPENSATING ─▶ CANCELLED
   │                └─(ReservationFailed)────────────────▶ CANCELLED
   └─(validation fail)────────────────────────────────────▶ FAILED
```

Each step is **idempotent** and **retriable**; the orchestrator persists `SagaStep` progress so a
crash mid-saga resumes correctly. Compensating actions are the inverse of forward actions
(release reservation, void/refund payment).

> Implementation: `order-service/.../application/saga/OrderSagaOrchestrator.java`.

---

## 8. Transactional Outbox — reliable event publishing

**Problem:** writing to the DB *and* publishing to Kafka in one atomic step is impossible
(dual-write). A crash between them loses or duplicates events.

**Solution:** in the same DB transaction that changes the aggregate, insert an `outbox` row.
A separate **relay** reads unpublished rows and sends them to Kafka, marking them sent. Consumers
dedupe on `eventId`, giving **at-least-once delivery with exactly-once effect**.

```mermaid
graph LR
    A[Business TX:<br/>UPDATE order<br/>+ INSERT outbox] -->|commit| DB[(PostgreSQL)]
    DB --> R{Outbox Relay}
    R -->|poll unpublished| DB
    R -->|publish| K[[Kafka]]
    R -->|mark SENT| DB
    K --> C[Consumers<br/>dedupe by eventId]
```

Two relay options are documented; the boilerplate ships the **polling publisher** (simple,
no extra infra) and notes **Debezium CDC** as the zero-latency, log-based production upgrade.

- **Polling** (`@Scheduled`): `SELECT ... WHERE status='NEW' ORDER BY created_at LIMIT n FOR UPDATE SKIP LOCKED`.
- **CDC (Debezium)**: streams the `outbox` table's WAL directly to Kafka; no polling lag, no app code.

> Implementation: `order-service/.../infrastructure/messaging/OutboxRelay.java` + `OutboxEntity`.

---

## 9. Asynchronous communication & event schemas

### 9.1 Topics

| Topic | Producer | Consumers | Key |
|---|---|---|---|
| `orders.order-created.v1` | order | payment, analytics | `orderId` |
| `orders.process-payment.v1` | order | payment | `orderId` |
| `payments.payment-processed.v1` | payment | order | `orderId` |
| `payments.payment-failed.v1` | payment | order | `orderId` |
| `orders.inventory-reserved.v1` | order | (internal/analytics) | `orderId` |
| `*.DLT` | error handler | ops tooling | original key |

Partitioning by `orderId` guarantees per-order ordering. Topic names are versioned (`.v1`).

### 9.2 Envelope

Every message shares a common envelope so infra concerns (id, tracing, versioning) are uniform:

```json
{
  "eventId": "d290f1ee-6c54-4b01-90e6-d701748f0851",
  "eventType": "OrderCreated",
  "version": 1,
  "occurredAt": "2026-07-27T10:15:30Z",
  "traceId": "0af7651916cd43dd8448eb211c80319c",
  "payload": { "...": "..." }
}
```

### 9.3 Schemas — Avro (production) / JSON (skeleton)

Contracts are defined once as Avro (`docs/schemas/*.avsc`) and, in production, enforced by a
**Schema Registry** with `BACKWARD` compatibility. The runnable skeleton uses JSON
(`spring-kafka` `JsonSerializer`) to avoid extra infra; switching to Avro is a serializer +
dependency change only. See [`docs/schemas/README.md`](schemas/README.md).

### 9.4 Retry + Dead-Letter

`spring-kafka`'s `DefaultErrorHandler` with exponential backoff retries transient failures, then
routes poison messages to `<topic>.DLT` via `DeadLetterPublishingRecoverer`. Business
(non-retryable) exceptions bypass retry and go straight to the DLT. A DLT consumer alerts ops
and supports manual/automated replay.

```
consume ──fail──▶ retry (backoff 1s,2s,4s ×3) ──still failing──▶ <topic>.DLT ──▶ alert + replay
                     ▲ transient only; BusinessException skips straight to DLT
```

---

## 10. Security & identity

### 10.1 Model — OAuth2 / OIDC with Keycloak

- **Keycloak** is the IdP; realm `onemobile` holds clients, roles and users.
- Clients: `onemobile-web` (public, PKCE), `onemobile-mobile` (public, PKCE),
  service accounts for machine-to-machine.
- Roles (realm): `CUSTOMER`, `CSR`, `OPS`, `ADMIN`. Fine-grained scopes: `order:write`,
  `order:read`, `payment:refund`, …

### 10.2 Token flow & propagation

```mermaid
sequenceDiagram
    participant App as SPA / Mobile
    participant KC as Keycloak
    participant GW as API Gateway
    participant SVC as Order Service

    App->>KC: OIDC Auth Code + PKCE
    KC-->>App: access_token (JWT) + refresh_token
    App->>GW: request + Bearer JWT
    GW->>GW: validate signature (JWKS), iss/aud/exp
    GW->>GW: strip client headers; inject X-User-Id / X-User-Roles
    GW->>SVC: forward + Bearer JWT (+ trusted headers)
    SVC->>SVC: re-validate JWT (resource server) + @PreAuthorize
```

**Defence in depth:** the gateway validates the JWT *and* each service is an OAuth2 **resource
server** that re-validates it. Services never trust the identity headers alone for
authorization — headers are for convenience/logging; the JWT is the authority. (In a locked-down
mesh you may trust gateway-signed headers, but the reference keeps full re-validation.)

### 10.3 Method-level security (RBAC / ABAC)

```java
@PreAuthorize("hasRole('CUSTOMER') and #cmd.customerId == authentication.name")   // ABAC: own data
public OrderView placeOrder(PlaceOrderCommand cmd) { ... }

@PreAuthorize("hasAnyRole('CSR','OPS')")                                          // RBAC
public OrderView getAnyOrder(UUID id) { ... }

@PreAuthorize("hasAuthority('SCOPE_payment:refund')")                             // scope-based
public void refund(UUID paymentId) { ... }
```

Enabled via `@EnableMethodSecurity`. A custom `JwtAuthenticationConverter` maps Keycloak
`realm_access.roles` → `ROLE_*` authorities and `scope` → `SCOPE_*`.

### 10.4 Secrets & transport

- TLS at the edge; mTLS optional inside the cluster (service mesh / Istio).
- Secrets from Kubernetes Secrets / Vault — never in images or Git.
- Short-lived access tokens (5 min) + rotating refresh tokens.

---

## 11. Resiliency & fault tolerance

Resilience4j guards every **outbound** call (PSP, inter-service HTTP). Order of decorators
(outermost→innermost): **Bulkhead → TimeLimiter → CircuitBreaker → Retry**.

| Pattern | Where | Config intent |
|---|---|---|
| **Circuit Breaker** | PSP client, gateway routes | Open at 50% failure over sliding window; half-open probes. |
| **Retry** | idempotent GETs, transient 5xx | 3 attempts, exponential backoff + jitter; never on non-idempotent writes. |
| **Rate Limiter** | expensive endpoints, PSP quota | Cap calls/sec to protect self & partner. |
| **Bulkhead** | per-dependency thread/semaphore pools | One slow dependency can't exhaust all threads. |
| **TimeLimiter** | all remote calls | Hard deadline; fail fast instead of hanging. |

**Fallbacks** are explicit and business-aware:

- Payment PSP circuit open → do **not** silently succeed. Park the saga in `PAYMENT_PENDING`,
  return `202`, and retry when the breaker closes (queue-based load levelling).
- User-profile lookup fails → serve last-known-good from Redis cache; degrade gracefully.

```java
@CircuitBreaker(name = "psp", fallbackMethod = "chargeFallback")
@Retry(name = "psp")
@Bulkhead(name = "psp", type = SEMAPHORE)
public PaymentResult charge(ChargeRequest r) { ... }

private PaymentResult chargeFallback(ChargeRequest r, CallNotPermittedException e) {
    return PaymentResult.deferred("PSP unavailable — will retry");   // saga stays PENDING
}
```

Config lives in each service's `application.yml` under `resilience4j.*` and is exposed as
metrics/health for the dashboards.

---

## 12. Observability & monitoring

**Three pillars, one correlation id.** Every request carries a `traceId`; logs, metrics and
traces all join on it.

```mermaid
graph LR
    subgraph services[Each service]
      M[Micrometer<br/>metrics] 
      T[Micrometer Tracing<br/>+ OTel]
      L[Logback JSON logs]
    end
    M -->|/actuator/prometheus scrape| P[Prometheus]
    T -->|OTLP| OC[OTel Collector]
    OC --> TM[Grafana Tempo]
    L -->|promtail / OTLP| LK[Grafana Loki]
    P & TM & LK --> G[Grafana<br/>unified dashboards]
```

- **Tracing** — `micrometer-tracing-bridge-otel` + OTLP exporter → **Tempo** (Jaeger is an
  alternative OTLP backend). Trace context propagates over HTTP (`traceparent`) *and* Kafka
  headers, so an order is traceable across the whole saga.
- **Metrics** — Micrometer → `/actuator/prometheus`; Prometheus scrapes. RED (Rate/Errors/
  Duration) per endpoint, plus domain metrics (`orders_placed_total`, `saga_compensations_total`,
  `payment_declines_total`) and Resilience4j/circuit-breaker gauges.
- **Logs** — structured JSON (Logback + logstash encoder) with `traceId`/`spanId`/`userId`
  injected via MDC; shipped to **Loki** (or ELK — Logstash/Elasticsearch/Kibana). One log query
  jumps to the trace and back.
- **Dashboards & alerts** — Grafana boards per service + an "Order funnel" board; Alertmanager
  rules on error rate, saga stuck-time, DLT depth, and breaker-open duration.

Correlation across pillars is enabled by exemplars (metric → trace) and derived fields (log →
trace) in Grafana.

---

## 13. CI/CD & deployment

### 13.1 Images — multi-stage + distroless

Each service Dockerfile builds the jar in a full JDK stage, then copies **only** the app layers
into a **distroless** Java 21 runtime (`gcr.io/distroless/java21-debian12:nonroot`): no shell,
no package manager, runs as non-root → tiny attack surface and image size. Spring Boot
layered-jar extraction keeps dependency layers cacheable.

### 13.2 Local — docker-compose

`docker-compose.yml` boots the whole platform: Kafka, Postgres×2, MongoDB, Redis, Keycloak,
Eureka, all services, and the observability stack (OTel Collector, Prometheus, Tempo, Loki,
Grafana). One `docker compose up` gives a full working environment.

### 13.3 Kubernetes

`k8s/` provides Namespace, ConfigMaps, Secrets, per-service Deployments + Services, an Ingress
(TLS), HorizontalPodAutoscalers, PodDisruptionBudgets and readiness/liveness/startup probes wired
to Actuator. Config via ConfigMap/Secret + Spring Cloud Kubernetes (or plain env). See
[`k8s/README.md`](../k8s/README.md).

### 13.4 Pipeline (reference)

```
build & unit test ─▶ integration test (Testcontainers) ─▶ SAST/deps scan (Trivy/OWASP)
   ─▶ build & sign image ─▶ push ─▶ deploy to staging (Helm/Argo) ─▶ smoke ─▶ prod (canary)
```

---

## 14. Non-functional targets & capacity

| Metric | Target |
|---|---|
| Order intake p99 latency | < 300 ms (write returns `202` after local TX; saga async) |
| Order intake availability | 99.95% |
| Saga completion (happy path) | < 3 s median |
| Throughput | 2,000 orders/s sustained, 10k/s burst (partition & scale Kafka + order svc) |
| RPO / RTO | RPO ≈ 0 (Outbox + replicated Kafka), RTO < 5 min (stateless redeploy) |

Scaling levers: Kafka partitions (per-order ordering preserved), stateless HPA on
CPU + custom `orders_inflight` metric, read replicas for query paths, Redis for hot reads.

---

## 15. Production hardening checklist

- [ ] Schema Registry (Avro, `BACKWARD` compat) instead of raw JSON.
- [ ] Debezium CDC outbox relay (drop polling lag).
- [ ] mTLS / service mesh (Istio/Linkerd) for east-west traffic.
- [ ] Vault / External Secrets for all credentials; no secrets in ConfigMaps.
- [ ] Kafka: `min.insync.replicas=2`, `acks=all`, idempotent producers, MirrorMaker DR.
- [ ] Postgres: HA (Patroni), PITR backups, connection pool (PgBouncer).
- [ ] Rate-limit + WAF + bot protection at the true edge (CDN / API-M).
- [ ] Chaos testing (kill brokers, inject PSP latency) validates every fallback.
- [ ] SLO dashboards + error budgets + paging alerts.
- [ ] DLT runbooks: inspect, fix, replay.

---

*See the module source under each service for the concrete implementation of every pattern
described here.*
