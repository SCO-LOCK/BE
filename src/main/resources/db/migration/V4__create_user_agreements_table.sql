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
