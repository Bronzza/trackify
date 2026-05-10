-- Composite indexes on Transaction to support reporting queries.
-- idx_tx_org_date covers the mandatory org isolation + date range filter used by all report queries.
-- idx_tx_org_cat_date adds category_id for CATEGORY groupBy and category filter paths.
-- idx_tx_org_type_date adds transaction_type for TYPE groupBy and type filter paths.

CREATE INDEX idx_tx_org_date      ON `Transaction`(organization_id, transaction_date);
CREATE INDEX idx_tx_org_cat_date  ON `Transaction`(organization_id, category_id, transaction_date);
CREATE INDEX idx_tx_org_type_date ON `Transaction`(organization_id, transaction_type, transaction_date);
