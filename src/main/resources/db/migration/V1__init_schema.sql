CREATE TABLE guest_users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE projects (
    id BIGINT NOT NULL AUTO_INCREMENT,
    guest_owner_id BIGINT,
    name VARCHAR(30) NOT NULL,
    client_name VARCHAR(30),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_projects_guest_owner_created (guest_owner_id, created_at),
    CONSTRAINT fk_projects_guest_owner FOREIGN KEY (guest_owner_id) REFERENCES guest_users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE criteria_versions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    project_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    source_text VARCHAR(2000),
    status ENUM('CONFIRMED', 'DRAFT') NOT NULL DEFAULT 'DRAFT',
    confirmed_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_criteria_project_version UNIQUE (project_id, version_no),
    CONSTRAINT fk_criteria_versions_project FOREIGN KEY (project_id) REFERENCES projects (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE criteria_files (
    id BIGINT NOT NULL AUTO_INCREMENT,
    criteria_version_id BIGINT NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(120) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    text_extraction_status ENUM('COMPLETED', 'FAILED', 'NOT_APPLICABLE', 'PENDING') NOT NULL DEFAULT 'PENDING',
    extracted_text LONGTEXT,
    delete_requested_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_criteria_files_version (criteria_version_id),
    CONSTRAINT fk_criteria_files_version FOREIGN KEY (criteria_version_id) REFERENCES criteria_versions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE criteria_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    criteria_version_id BIGINT NOT NULL,
    item_order INT NOT NULL,
    title VARCHAR(30) NOT NULL,
    content TEXT NOT NULL,
    source_ids JSON,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_criteria_items_order UNIQUE (criteria_version_id, item_order),
    CONSTRAINT fk_criteria_items_version FOREIGN KEY (criteria_version_id) REFERENCES criteria_versions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE criteria_extraction_runs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    criteria_version_id BIGINT NOT NULL,
    status ENUM('COMPLETED', 'FAILED', 'PENDING', 'PROCESSING') NOT NULL DEFAULT 'PENDING',
    result_json JSON,
    model_name VARCHAR(100),
    prompt_version VARCHAR(40),
    error_code VARCHAR(60),
    error_message VARCHAR(500),
    started_at DATETIME(6),
    llm_called_at DATETIME(6),
    finished_at DATETIME(6),
    idempotency_key VARCHAR(128),
    attempt_number INT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_extraction_version_created (criteria_version_id, created_at),
    INDEX idx_extraction_status_created (status, created_at),
    CONSTRAINT fk_extraction_runs_version FOREIGN KEY (criteria_version_id) REFERENCES criteria_versions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE client_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    project_id BIGINT NOT NULL,
    request_text VARCHAR(2000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_client_requests_project_created (project_id, created_at),
    CONSTRAINT fk_client_requests_project FOREIGN KEY (project_id) REFERENCES projects (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE request_analysis_runs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    client_request_id BIGINT NOT NULL,
    criteria_version_id BIGINT NOT NULL,
    status ENUM('COMPLETED', 'FAILED', 'PENDING', 'PROCESSING') NOT NULL DEFAULT 'PENDING',
    result_json JSON,
    model_name VARCHAR(100),
    prompt_version VARCHAR(40),
    error_code VARCHAR(60),
    error_message VARCHAR(500),
    started_at DATETIME(6),
    llm_called_at DATETIME(6),
    finished_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_request_analysis_request_created (client_request_id, created_at),
    INDEX idx_request_analysis_criteria (criteria_version_id),
    INDEX idx_request_analysis_status_created (status, created_at),
    CONSTRAINT fk_analysis_runs_request FOREIGN KEY (client_request_id) REFERENCES client_requests (id),
    CONSTRAINT fk_analysis_runs_version FOREIGN KEY (criteria_version_id) REFERENCES criteria_versions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE request_analysis_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    request_analysis_run_id BIGINT NOT NULL,
    item_order INT NOT NULL,
    title TEXT NOT NULL,
    request_excerpt TEXT,
    classification ENUM('AMBIGUOUS', 'BASELINE_CHANGE', 'MISSING_INFO', 'TECH_CHECK') NOT NULL,
    reason TEXT NOT NULL,
    criteria_evidence TEXT,
    suggested_question TEXT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_request_analysis_items_order UNIQUE (request_analysis_run_id, item_order),
    CONSTRAINT fk_analysis_items_run FOREIGN KEY (request_analysis_run_id) REFERENCES request_analysis_runs (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
