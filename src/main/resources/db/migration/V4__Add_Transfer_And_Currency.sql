-- Account: add currency column (backward-compatible — existing rows get default 'USD')
ALTER TABLE Account
    ADD COLUMN currency CHAR(3) NOT NULL DEFAULT 'USD';

-- Transaction: add transfer tracking, org denormalization, and idempotency columns
ALTER TABLE `Transaction`
    ADD COLUMN transfer_id     VARCHAR(36)  NULL,
    ADD COLUMN organization_id INT          NULL,
    ADD COLUMN idempotency_key VARCHAR(255) NULL,
    ADD CONSTRAINT fk_transaction_organization
        FOREIGN KEY (organization_id) REFERENCES Organization (organization_id),
    ADD CONSTRAINT uq_transaction_org_idempotency_key
        UNIQUE (organization_id, idempotency_key);

-- Performance indexes on Transaction hot-path columns
CREATE INDEX idx_transaction_account_id  ON `Transaction` (account_id);
CREATE INDEX idx_transaction_category_id ON `Transaction` (category_id);
CREATE INDEX idx_transaction_date        ON `Transaction` (transaction_date);
CREATE INDEX idx_transaction_type        ON `Transaction` (transaction_type);
