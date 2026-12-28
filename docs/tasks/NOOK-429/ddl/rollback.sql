ALTER TABLE group_share_links DROP COLUMN suspended_by_visibility;
ALTER TABLE user_groups DROP INDEX idx_visibility_deleted_at, DROP COLUMN visibility;
