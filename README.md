# OneMobile — Order Management Platform

![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)
![Java](https://img.shields.io/badge/Java-21%2B-orange.svg?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-6DB33F.svg?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0-6DB33F.svg?logo=spring&logoColor=white)
![Apache Kafka](https://img.shields.io/badge/Apache%20Kafka-event--driven-231F20.svg?logo=apachekafka&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-distroless-2496ED.svg?logo=docker&logoColor=white)
![Kubernetes](https://img.shields.io/badge/Kubernetes-ready-326CE5.svg?logo=kubernetes&logoColor=white)

> A production-grade, event-driven **Order Management System** for selling multi-brand
> mobile phones and devices, built with **Java 21**, **Spring Boot 3.x** and **Spring Cloud**.

OneMobile demonstrates a reference telecom-retail microservices architecture: an API Gateway,
service discovery, three DDD-aligned core services (User/Auth, Order, Payment), the
**Saga (orchestration)** + **Transactional Outbox** patterns over **Apache Kafka**, centralised
**OAuth2/OIDC** security via **Keycloak**, **Resilience4j** fault tolerance, and a full
**observability** stack (OpenTelemetry, Prometheus, Grafana, Tempo, Loki).

---

## 1. Repository layout

```
OneMobile/
├── pom.xml                      # Parent (BOM) — manages all module versions
├── docker-compose.yml           # One command to boot the whole platform + infra
├── .env.example                 # Copy to .env and adjust ports/passwords
│
├── common-lib/                  # Shared events, DTOs, security context, constants
├── discovery-server/            # Netflix Eureka service registry
├── api-gateway/                 # Spring Cloud Gateway — routing, rate-limit, SSL, JWT
│
├── user-service/                # DDD: identity & profiles  (MongoDB)
├── order-service/               # DDD: orders + Saga orchestrator + Outbox (PostgreSQL)
├── payment-service/             # DDD: payments + Outbox (PostgreSQL)
│
├── infra/                       # Keycloak realm, Prometheus, Grafana, OTel, Loki configs
├── k8s/                         # Kubernetes manifests (Deployments, Services, Ingress, ...)
└── docs/
    ├── ARCHITECTURE.md          # The full architectural blueprint (READ THIS FIRST)
    ├── diagrams/                # Mermaid C4 + sequence diagrams
    └── schemas/                 # Avro (.avsc) event contracts
```

## 2. Core services & ports

| Service            | Port  | Datastore          | Responsibility (bounded context)                     |
|--------------------|-------|--------------------|------------------------------------------------------|
| discovery-server   | 8761  | —                  | Eureka registry                                      |
| api-gateway        | 8080  | Redis (rate-limit) | Edge routing, JWT validation, rate limiting, SSL     |
| user-service       | 8081  | MongoDB            | Users, roles, profiles, addresses                    |
| order-service      | 8082  | PostgreSQL         | Order aggregate, **Saga orchestrator**, Outbox       |
| payment-service    | 8083  | PostgreSQL         | Payment aggregate, Outbox                            |
| keycloak           | 8180  | PostgreSQL         | OIDC Identity Provider                               |
| kafka              | 9092  | —                  | Event backbone                                       |
| prometheus         | 9090  | —                  | Metrics scraping                                     |
| grafana            | 3000  | —                  | Dashboards (metrics/traces/logs)                     |
| tempo              | 3200  | —                  | Distributed traces (OTLP)                            |
| loki               | 3100  | —                  | Log aggregation                                      |

## 3. Quick start (local, Docker Compose)

```bash
cp .env.example .env
docker compose up -d --build
```

Then:

- Gateway .......... http://localhost:8080
- Eureka ........... http://localhost:8761
- Keycloak ......... http://localhost:8180  (admin / admin)
- Grafana ......... http://localhost:3000  (admin / admin)
- Prometheus ...... http://localhost:9090

Obtain a token and place an order (see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) §12 for the
full walkthrough):

```bash
# 1) get an access token from Keycloak (password grant, demo user)
TOKEN=$(curl -s -X POST http://localhost:8180/realms/onemobile/protocol/openid-connect/token \
  -d client_id=onemobile-web -d grant_type=password \
  -d username=alice -d password=alice | jq -r .access_token)

# 2) place an order through the gateway
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"items":[{"sku":"IPHONE-15-PRO-256-BLK","brand":"Apple","quantity":1,"unitPrice":1199.00}],
       "paymentMethodToken":"pm_visa_demo"}'
```

## 4. Build from source

```bash
./mvnw clean verify        # builds every module, runs tests
```

> Requires only **JDK 21+** — the bundled **Maven Wrapper** (`./mvnw`, script-only mode)
> downloads Maven 3.9.9 on first use, so no host Maven install is needed. On Windows use
> `mvnw.cmd`. Each service produces a Spring Boot layered fat-jar and a **distroless** Docker image
> via a multi-stage build. Build one image directly with:
>
> ```bash
> docker build -f order-service/Dockerfile -t onemobile/order-service .
> ```
>
> (build context is the repo root so the multi-module build can see the parent POM + `common-lib`).

## 5. Where to read next

1. **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — the full blueprint: C4 diagrams, DDD
   bounded contexts, the Saga + Outbox flow, security, resiliency, and observability design.
2. `docs/diagrams/` — rendered Mermaid diagrams.
3. `docs/schemas/` — the Avro event contracts.
4. `k8s/README.md` — deploying to Kubernetes.

## 6. License

Released under the **MIT License** — see [LICENSE](LICENSE).

---
*Reference implementation — see `docs/ARCHITECTURE.md` for the production hardening checklist.*
