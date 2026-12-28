CREATE TABLE IF NOT EXISTS recap_notifications (
    user_id BIGINT NOT NULL COMMENT '알림 대상 회원 ID',
    recap_year SMALLINT NOT NULL COMMENT '결산 연도',
    status VARCHAR(16) NOT NULL COMMENT '발송 상태 CLAIMED, SENT, FAILED, PARTIAL',
    created_at DATETIME(6) NOT NULL COMMENT '발송 선점 시각 UTC',
    updated_at DATETIME(6) NOT NULL COMMENT '상태 변경 시각 UTC',
    PRIMARY KEY (user_id, recap_year)
) COMMENT='회원별 연말 결산 알림 발송 이력';
