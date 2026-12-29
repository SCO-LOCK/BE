-- V1에서 만든 프로젝트 소유자 컬럼을 V3에서 생성한 회원 테이블에 연결한다.
ALTER TABLE projects
    ADD CONSTRAINT fk_projects_owner
        FOREIGN KEY (owner_id) REFERENCES users (id);
