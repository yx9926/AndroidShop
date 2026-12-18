ALTER TABLE products ADD COLUMN gallery VARCHAR(1024);
ALTER TABLE orders
  ADD COLUMN closed_at DATETIME(6),
  ADD COLUMN refund_at DATETIME(6),
  ADD COLUMN close_reason VARCHAR(255),
  ADD COLUMN refund_reason VARCHAR(255),
  ADD COLUMN refund_result VARCHAR(255),
  ADD COLUMN before_refund VARCHAR(255),
  ADD COLUMN coupon_id BIGINT,
  ADD COLUMN discount DECIMAL(12,2),
  ADD INDEX idx_expiry(status,created_at);

CREATE TABLE IF NOT EXISTS shop_offers (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, threshold_amount DECIMAL(12,2) NOT NULL,
  amount DECIMAL(12,2) NOT NULL, expires_at DATETIME(6) NOT NULL, welcome BOOLEAN NOT NULL
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS shop_vouchers (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, offer_id BIGINT NOT NULL,
  order_id BIGINT, UNIQUE KEY uk_voucher (user_id,offer_id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS shop_notices (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, order_id BIGINT,
  content VARCHAR(255) NOT NULL, created_at DATETIME(6) NOT NULL, seen BOOLEAN NOT NULL,
  INDEX idx_inbox(user_id,id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS shop_reviews (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
  content VARCHAR(255) NOT NULL, rating INT NOT NULL, created_at DATETIME(6) NOT NULL,
  UNIQUE KEY uk_review(order_id,product_id), INDEX idx_review(product_id,id)
) ENGINE=InnoDB;
