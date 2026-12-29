-- 프로젝트와 하위 데이터는 유지하고 이전 게스트 소유 관계만 제거한다.
ALTER TABLE projects
    DROP FOREIGN KEY fk_projects_guest_owner;

ALTER TABLE projects
    DROP INDEX idx_projects_guest_owner_created,
    DROP COLUMN guest_owner_id;

DROP TABLE guest_users;
