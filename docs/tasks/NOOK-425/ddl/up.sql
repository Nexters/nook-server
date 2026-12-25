CREATE TABLE IF NOT EXISTS weekly_place_connection_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '알림 식별자',
    user_id BIGINT NOT NULL COMMENT '알림 소유자 식별자',
    notification_date DATE NOT NULL COMMENT '주간 알림의 KST 금요일 날짜',
    unlinked_post_count BIGINT NOT NULL COMMENT '알림 생성 당시 미연결 게시물 수',
    read_at TIMESTAMP(6) NULL COMMENT '최초 읽음 시각',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '알림 생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '알림 수정 시각',
    PRIMARY KEY (id),
    UNIQUE INDEX idx_u_user_id_notification_date (user_id, notification_date),
    INDEX idx_user_id_id (user_id, id),
    INDEX idx_user_id_read_at (user_id, read_at)
) COMMENT '주간 장소 미연결 알림 이력';

CREATE TABLE IF NOT EXISTS disabled_weekly_place_notifications (
    user_id BIGINT NOT NULL COMMENT '주간 알림을 끈 회원 식별자',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '설정 생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '설정 수정 시각',
    PRIMARY KEY (user_id)
) COMMENT '주간 장소 미연결 알림 비활성 설정';
