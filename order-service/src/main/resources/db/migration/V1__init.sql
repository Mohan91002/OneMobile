-- OneMobile Order Service schema (Flyway V1)

CREATE TABLE orders (
    id                   UUID         PRIMARY KEY,
    customer_id          UUID         NOT NULL,
    status               VARCHAR(32)  NOT NULL,
    currency             VARCHAR(3)   NOT NULL,
    total_amount         NUMERIC(12,2) NOT NULL,
    payment_method_token VARCHAR(255) NOT NULL,
    reservation_id       UUID,
    failure_reason       VARCHAR(512),
    created_at           TIMESTAMPTZ  NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL,
    version              BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_orders_customer ON orders (customer_id, created_at DESC);
CREATE INDEX idx_orders_status   ON orders (status);

CREATE TABLE order_line (
    id         BIGSERIAL     PRIMARY KEY,
    order_id   UUID          NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    sku        VARCHAR(64)   NOT NULL,
    brand      VARCHAR(64)   NOT NULL,
    quantity   INTEGER       NOT NULL,
    unit_price NUMERIC(12,2) NOT NULL
);
CREATE INDEX idx_order_line_order ON order_line (order_id);

-- Transactional Outbox
CREATE TABLE outbox (
    id             UUID         PRIMARY KEY,
    aggregate_type VARCHAR(64)  NOT NULL,
    aggregate_id   VARCHAR(64)  NOT NULL,
    event_type     VARCHAR(64)  NOT NULL,
    topic          VARCHAR(128) NOT NULL,
    payload        TEXT         NOT NULL,
    status         VARCHAR(16)  NOT NULL DEFAULT 'NEW',
    created_at     TIMESTAMPTZ  NOT NULL,
    sent_at        TIMESTAMPTZ,
    attempts       INTEGER      NOT NULL DEFAULT 0
);
-- Relay hot path: fetch oldest NEW rows quickly.
CREATE INDEX idx_outbox_new ON outbox (created_at) WHERE status = 'NEW';

-- Inbound idempotency ledger (exactly-once effect for consumed events)
CREATE TABLE processed_event (
    event_id    UUID        PRIMARY KEY,
    consumed_at TIMESTAMPTZ NOT NULL
);
