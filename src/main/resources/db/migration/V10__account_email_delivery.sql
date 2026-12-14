CREATE TABLE account_mail (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    recipient VARCHAR(150) NOT NULL,
    purpose VARCHAR(12) NOT NULL,
    link VARCHAR(1500) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    available_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE(user_id,purpose),
    INDEX(available_at),
    FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
);
