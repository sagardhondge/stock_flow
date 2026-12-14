ALTER TABLE users ADD credentials_version BIGINT NOT NULL DEFAULT 0, ADD seller_reviewed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE categories ADD parent_id BIGINT NULL, ADD FOREIGN KEY (parent_id) REFERENCES categories(id);
ALTER TABLE products ADD archived BOOLEAN NOT NULL DEFAULT FALSE, ADD list_price DECIMAL(12,2) NULL;
ALTER TABLE order_items ADD list_price DECIMAL(12,2) NULL, ADD shipped_quantity INT NOT NULL DEFAULT 0;
UPDATE order_items i JOIN customer_orders o ON o.id=i.customer_order_id SET i.shipped_quantity=i.quantity WHERE o.status IN ('SHIPPED','DELIVERED');
CREATE TABLE inventory_history (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, product_id BIGINT NOT NULL, reason VARCHAR(40) NOT NULL,
 on_hand INT NOT NULL, reserved INT NOT NULL, recorded_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(product_id) REFERENCES products(id), INDEX(product_id,id)
);
INSERT INTO inventory_history(product_id,reason,on_hand,reserved)
 SELECT product_id,'Opening balance',quantity_on_hand,quantity_reserved FROM inventory;
CREATE TABLE password_resets (
 user_id BIGINT PRIMARY KEY, token_hash CHAR(64) UNIQUE NOT NULL, expires_at DATETIME(6) NOT NULL,
 FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE TABLE notifications (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, subject VARCHAR(160) NOT NULL,
 body TEXT NOT NULL, read_at DATETIME(6) NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, INDEX(user_id,id)
);
CREATE TABLE local_recovery_mail (
 user_id BIGINT PRIMARY KEY, recovery_link VARCHAR(700) NOT NULL, expires_at DATETIME(6) NOT NULL,
 FOREIGN KEY(user_id) REFERENCES password_resets(user_id) ON DELETE CASCADE
);
