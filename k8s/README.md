# OneMobile on Kubernetes

These manifests deploy the **OneMobile application tier** (discovery, gateway, and the three
services) plus edge Ingress, autoscaling and disruption budgets. Stateful backing infrastructure
(Postgres, Kafka, Redis, MongoDB, Keycloak) is intentionally **not** modeled as raw Deployments —
in production it should come from purpose-built operators/Helm charts:

| Dependency | Recommended operator / chart |
|---|---|
| PostgreSQL (orders, payments) | CloudNativePG or Zalando Postgres Operator |
| Apache Kafka | Strimzi |
| Redis | Bitnami Redis / Redis Operator |
| MongoDB | MongoDB Community/Enterprise Operator |
| Keycloak | Keycloak Operator |
| Observability | kube-prometheus-stack, Grafana Tempo & Loki, OTel Operator |

The `onemobile-config` ConfigMap points at the service DNS names those charts create (adjust to
match your release names).

## Apply order

```bash
kubectl apply -f 00-namespace.yaml
kubectl apply -f 01-config.yaml          # edit the Secret values first (or use External Secrets)
kubectl apply -f 10-discovery-server.yaml
kubectl apply -f 11-api-gateway.yaml
kubectl apply -f 12-user-service.yaml
kubectl apply -f 13-order-service.yaml
kubectl apply -f 14-payment-service.yaml
kubectl apply -f 20-ingress.yaml
kubectl apply -f 30-autoscaling.yaml
```

or simply `kubectl apply -f k8s/`.

## Notes

- **Images**: build & push first — `docker build -f order-service/Dockerfile -t <registry>/onemobile/order-service:1.0.0 .` (repeat per service) and update the `image:` fields / your registry prefix.
- **Secrets**: `01-config.yaml` uses placeholder `CHANGE_ME` values for readability. Replace with
  Sealed Secrets / External Secrets / Vault — never commit real credentials.
- **Health**: probes hit Spring Boot Actuator (`/actuator/health/liveness|readiness`), enabled via
  `management.endpoint.health.probes.enabled=true` in each service.
- **Discovery HA**: for a highly-available Eureka, scale `discovery-server` to 2–3 replicas with a
  headless Service and peer `eureka.client.service-url` entries; or drop Eureka entirely and rely
  on Kubernetes-native DNS + `spring-cloud-kubernetes`.
- **Autoscaling**: HPAs target 70% CPU; add custom metrics (e.g. `orders_inflight`, Kafka consumer
  lag via KEDA) for workload-aware scaling.
- **mTLS / east-west**: install a service mesh (Istio/Linkerd) for automatic mTLS between pods.
