-- Partners and their credit balance.
CREATE TABLE partners (
    id         UUID           PRIMARY KEY,
    name       VARCHAR(255)   NOT NULL,
    balance    NUMERIC(19, 2) NOT NULL DEFAULT 0,
    version    BIGINT         NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ    NOT NULL,
    updated_at TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_partners_balance_non_negative CHECK (balance >= 0)
);

-- Credit movements (transactions).
CREATE TABLE transactions (
    id              UUID           PRIMARY KEY,
    partner_id      UUID           NOT NULL REFERENCES partners (id),
    type            VARCHAR(16)    NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    reason          VARCHAR(500)   NOT NULL,
    idempotency_key VARCHAR(255)   NOT NULL,
    status          VARCHAR(16)    NOT NULL,
    failure_reason  VARCHAR(500),
    version         BIGINT         NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ    NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0),
    -- Idempotency: a given key can map to at most one transaction.
    CONSTRAINT uq_transactions_idempotency_key UNIQUE (idempotency_key)
);

-- History queries: a partner's transactions, most recent first.
CREATE INDEX idx_transactions_partner_created ON transactions (partner_id, created_at DESC);

-- Reconciliation scan: pending transactions ordered by age.
CREATE INDEX idx_transactions_status_created ON transactions (status, created_at);
