CREATE TABLE IF NOT EXISTS annual_recaps (
    recap_year SMALLINT NOT NULL COMMENT '결산 연도',
    user_id BIGINT NOT NULL COMMENT '회원 ID, 0은 전체 집계',
    payload JSON NOT NULL COMMENT '확정된 결산 내용',
    created_at DATETIME(6) NOT NULL COMMENT '생성 시각 UTC',
    updated_at DATETIME(6) NOT NULL COMMENT '변경 시각 UTC',
    PRIMARY KEY (user_id, recap_year),
    INDEX idx_recap_year (recap_year)
) COMMENT='연말 결산 고정 집계';
