-- 기존 프로젝트는 회원에게 자동 배정하지 않는다.
ALTER TABLE projects
    ADD COLUMN owner_id BIGINT NULL AFTER id,
    ADD INDEX idx_projects_owner_created (owner_id, created_at),
    ADD CONSTRAINT fk_projects_owner
        FOREIGN KEY (owner_id) REFERENCES users (id);
