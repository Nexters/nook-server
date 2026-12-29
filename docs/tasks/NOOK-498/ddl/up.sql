CREATE TABLE IF NOT EXISTS admin_push_templates (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '템플릿 ID',
    draft JSON NOT NULL COMMENT '이름과 제목, 본문 및 활성 여부',
    actor VARCHAR(320) NOT NULL COMMENT '마지막 편집자',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정 시각',
    PRIMARY KEY (id)
) COMMENT='관리자 리캡 푸시 템플릿';

CREATE TABLE IF NOT EXISTS admin_push_campaigns (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '발송 ID',
    review_key CHAR(64) NOT NULL COMMENT '검토 요청 중복 방지 키',
    request_json JSON NOT NULL COMMENT '발송 시점 문구와 입력값, 테스트 대상',
    actor VARCHAR(320) NOT NULL COMMENT '발송 요청 관리자',
    status VARCHAR(16) NOT NULL COMMENT 'QUEUED RUNNING DONE FAILED CHANGED',
    members INT NOT NULL COMMENT '검토 회원 수',
    devices INT NOT NULL COMMENT '검토 기기 수',
    accepted INT NOT NULL DEFAULT 0 COMMENT 'FCM 접수 기기 수',
    failed INT NOT NULL DEFAULT 0 COMMENT 'FCM 실패 기기 수',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '요청 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '처리 시각',
    PRIMARY KEY (id),
    UNIQUE INDEX idx_u_review_key (review_key),
    INDEX idx_status_id (status,id)
) COMMENT='관리자 리캡 발송 대기열과 결과';
