CREATE TABLE IF NOT EXISTS map_activity_events (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '지도 행동 기록 식별자',
    member_id BIGINT NOT NULL COMMENT '인증 회원 식별자',
    event_id CHAR(36) NOT NULL COMMENT '클라이언트가 행동마다 생성하는 UUID',
    event_name VARCHAR(30) NOT NULL COMMENT '지도 및 공유 행동 유형',
    occurred_at TIMESTAMP(6) NOT NULL COMMENT '행동이 발생한 시각',
    platform VARCHAR(10) NOT NULL COMMENT '행동이 발생한 플랫폼',
    entry_screen VARCHAR(40) NOT NULL COMMENT '행동 진입 화면 식별자',
    place_id BIGINT NULL COMMENT '장소 시트 또는 외부 지도 이동의 장소 식별자',
    share_target VARCHAR(10) NULL COMMENT '공유 시트의 게시물 또는 아카이브 유형',
    share_target_id BIGINT NULL COMMENT '공유 시트 대상 식별자',
    external_map_app VARCHAR(10) NULL COMMENT '사용자가 선택한 외부 지도 앱',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '서버가 이벤트를 저장한 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '서버가 이벤트를 마지막으로 수정한 시각',
    PRIMARY KEY (id),
    UNIQUE INDEX idx_u_member_id_event_id (member_id, event_id),
    INDEX idx_occurred_at (occurred_at)
) COMMENT '지도 및 공유 행동 분석 이벤트';
