# Event Contracts

These `.avsc` files are the **source of truth** for OneMobile's inter-service events. In
production they are published to a **Schema Registry** (Confluent / Apicurio) with a
`BACKWARD` compatibility policy so producers can evolve without breaking consumers.

| Schema | Topic | Producer → Consumers |
|---|---|---|
| `OrderCreated.avsc` | `orders.order-created.v1` | order → payment, analytics |
| `ProcessPayment.avsc` | `orders.process-payment.v1` | order → payment |
| `InventoryReserved.avsc` | `orders.inventory-reserved.v1` | order → analytics |
| `PaymentProcessed.avsc` | `payments.payment-processed.v1` | payment → order |
| `PaymentFailed.avsc` | `payments.payment-failed.v1` | payment → order |

All payloads are wrapped in the common `EventEnvelope` (`eventId`, `eventType`, `version`,
`occurredAt`, `traceId`, `payload`).

## Runtime serialization

- **Skeleton (this repo):** JSON via `spring-kafka` `JsonSerializer`/`JsonDeserializer`
  (`common-lib` event records mirror these schemas). No registry required — good for local dev.
- **Production:** generate Java types from these `.avsc` with `avro-maven-plugin`, use
  `KafkaAvroSerializer`, and point `schema.registry.url` at the registry. Only the serializer +
  dependencies change; topics, keys and flow are identical.

## Compatibility rules

- Add fields only with a `default` (BACKWARD compatible).
- Never remove/rename a field in the same major version — bump the topic (`.v2`) instead.
- Keys are `orderId` to preserve per-order ordering across partitions.
