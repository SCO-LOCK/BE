CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    provider ENUM('GOOGLE', 'KAKAO') NOT NULL,
    provider_id VARCHAR(255) COLLATE utf8mb4_bin NOT NULL,
    email VARCHAR(254),
    display_name VARCHAR(100),
    profile_image_url VARCHAR(1024),
    last_login_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_provider_provider_id UNIQUE (provider, provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;