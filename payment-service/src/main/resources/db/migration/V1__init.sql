-- OneMobile Payment Service schema (Flyway V1)

CREATE TABLE payment (
    id             UUID          PRIMARY KEY,
    order_id       UUID          NOT NULL UNIQUE,   -- one payment per order -> charge idempotency
    customer_id    UUID          NOT NULL,
    amount         NUMERIC(12,2) NOT NULL,
    currency       VARCHAR(3)    NOT NULL,
    status         VARCHAR(32)   NOT NULL,
    psp_reference  VARCHAR(255),
    failure_reason VARCHAR(512),
    created_at     TIMESTAMPTZ   NOT NULL,
    updated_at     TIMESTAMPTZ   NOT NULL,
    version        BIGINT        NOT NULL DEFAULT 0
);
CREATE INDEX idx_payment_customer ON payment (customer_id, created_at DESC);
CREATE INDEX idx_payment_status   ON payment (status);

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
