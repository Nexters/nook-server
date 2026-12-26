ALTER TABLE posts
    ADD COLUMN publication_restriction VARCHAR(20) NOT NULL DEFAULT 'NONE' COMMENT '게시물 공개 제한 상태',
    ALGORITHM=INSTANT;
