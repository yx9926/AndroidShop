-- 仅用于新环境。已存在的表不删除、不清空。生产环境请另行配置最小权限账号。
CREATE DATABASE IF NOT EXISTS mall CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE mall;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS product_images (
  id VARCHAR(255) PRIMARY KEY,
  content LONGBLOB,
  media_type VARCHAR(255)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS products (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  category VARCHAR(255) NOT NULL,
  description VARCHAR(255) NOT NULL,
  cover VARCHAR(255) NOT NULL,
  price DECIMAL(12,2) NOT NULL,
  original_price DECIMAL(12,2) NOT NULL,
  stock INT NOT NULL,
  sales INT NOT NULL,
  published BOOLEAN NOT NULL DEFAULT FALSE,
  INDEX idx_visible_category (published, category)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cart_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  checked BIT(1) NOT NULL,
  UNIQUE KEY uk_cart_product (user_id, product_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS orders (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(255) NOT NULL UNIQUE,
  user_id BIGINT NOT NULL,
  request_id VARCHAR(64),
  request_hash VARCHAR(255),
  total DECIMAL(12,2) NOT NULL,
  receiver VARCHAR(255) NOT NULL,
  phone VARCHAR(255) NOT NULL,
  address VARCHAR(255) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  UNIQUE KEY uk_order_request (user_id, request_id),
  INDEX idx_order_history (user_id, created_at, id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS order_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  name VARCHAR(255) NOT NULL,
  cover VARCHAR(255) NOT NULL,
  price DECIMAL(12,2) NOT NULL,
  quantity INT NOT NULL,
  INDEX idx_order_items (order_id)
) ENGINE=InnoDB;
