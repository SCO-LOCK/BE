CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    provider ENUM('GOOGLE', 'KAKAO') NOT NULL,
    provider_id VARCHAR(255) COLLATE utf8mb4_bin NOT NULL,
    email VARCHAR(254),
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    display_name VARCHAR(100),
    profile_image_url VARCHAR(1024),
    last_login_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_provider_provider_id UNIQUE (provider, provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE user_agreements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    agreement_type ENUM('PRIVACY_CONSENT', 'TERMS_OF_SERVICE') NOT NULL,
    agreement_version VARCHAR(50) COLLATE utf8mb4_bin NOT NULL,
    agreed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_agreements_user_type_version UNIQUE (user_id, agreement_type, agreement_version),
    CONSTRAINT fk_user_agreements_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE auth_sessions (
    id BINARY(16) NOT NULL,
    user_id BIGINT NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6),
    version BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_auth_sessions_user_id (user_id),

    CONSTRAINT uk_auth_sessions_refresh_token_hash
        UNIQUE (refresh_token_hash),

    CONSTRAINT fk_auth_sessions_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- V1의 프로젝트는 비어 있어야 한다. 기존 소유자 번호를 회원 ID로 변환하지 않는다.
ALTER TABLE projects
    ADD COLUMN owner_id BIGINT NOT NULL AFTER id,
    ADD INDEX idx_projects_owner_created (owner_id, created_at),
    ADD CONSTRAINT fk_projects_owner FOREIGN KEY (owner_id) REFERENCES users (id);

ALTER TABLE projects DROP FOREIGN KEY fk_projects_guest_owner;

ALTER TABLE projects
    DROP INDEX idx_projects_guest_owner_created,
    DROP COLUMN guest_owner_id;

DROP TABLE guest_users;
