ALTER TABLE user_groups
    ADD COLUMN visibility VARCHAR(16) NOT NULL DEFAULT 'PUBLIC' COMMENT '아카이브 공개 범위',
    ADD INDEX idx_visibility_deleted_at (visibility, deleted_at);

ALTER TABLE group_share_links
    ADD COLUMN suspended_by_visibility TINYINT(1) NOT NULL DEFAULT 0 COMMENT '공개 상태로 돌아올 때 기존 구독을 복구할 링크';
