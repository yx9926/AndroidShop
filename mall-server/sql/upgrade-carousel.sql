-- 在目标商城库执行。起止时间为 Unix 毫秒。无开关记录时默认开启。
CREATE TABLE IF NOT EXISTS home_carousel (
  id BIGINT PRIMARY KEY,
  enabled BOOLEAN NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS home_carousel_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  product_id BIGINT NOT NULL,
  sort_order INT NOT NULL,
  revision BIGINT NOT NULL DEFAULT 0,
  enabled BOOLEAN NOT NULL,
  starts_at BIGINT,
  ends_at BIGINT,
  INDEX idx_carousel_order (sort_order, id)
) ENGINE=InnoDB;
