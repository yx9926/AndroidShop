-- Existing MySQL databases only. Run once before upgrading if Hibernate schema updates are disabled.
ALTER TABLE orders
  ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT '已完成',
  ADD COLUMN paid_at DATETIME(6),
  ADD COLUMN shipped_at DATETIME(6),
  ADD COLUMN received_at DATETIME(6),
  ADD COLUMN completed_at DATETIME(6);
