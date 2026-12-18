-- 已完成轮播升级的 MySQL 8 库。可重复执行。
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns
  WHERE table_schema=DATABASE() AND table_name='home_carousel_items' AND column_name='revision'),
  'SELECT 1','ALTER TABLE home_carousel_items ADD COLUMN revision BIGINT NOT NULL DEFAULT 0');
PREPARE batch2 FROM @ddl;
EXECUTE batch2;
DEALLOCATE PREPARE batch2;

CREATE TABLE IF NOT EXISTS login_sessions (
  digest VARCHAR(64) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  expires_at BIGINT NOT NULL,
  INDEX idx_session_expiry (expires_at)
) ENGINE=InnoDB;
