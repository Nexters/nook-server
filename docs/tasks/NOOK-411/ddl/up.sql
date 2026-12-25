CREATE TABLE IF NOT EXISTS discover_feed_sessions (
    session_id CHAR(36) NOT NULL COMMENT '추천 피드 세션 식별자',
    post_ids LONGTEXT NOT NULL COMMENT '세션 내 추천 게시물 식별자 순서',
    expires_at TIMESTAMP(6) NOT NULL COMMENT '활동 후 30분 세션 만료 시각',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '세션 생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '세션 수정 시각',
    PRIMARY KEY (session_id),
    INDEX idx_expires_at (expires_at)
) COMMENT 'Discover 추천 피드 세션';

CREATE TABLE IF NOT EXISTS discover_curations (
    id CHAR(36) NOT NULL COMMENT '큐레이션 식별자',
    week_start DATE NOT NULL COMMENT '선정 주의 월요일 KST 날짜',
    slot INT NOT NULL COMMENT '해당 주의 배치 순서',
    tag_code VARCHAR(64) NOT NULL COMMENT '공식 장소 태그 코드',
    category VARCHAR(20) NOT NULL COMMENT '장소 업종 그룹',
    title VARCHAR(100) NOT NULL COMMENT '큐레이션 표시 제목',
    post_ids LONGTEXT NOT NULL COMMENT '최근 저장순 게시물 식별자',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '큐레이션 생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '큐레이션 수정 시각',
    PRIMARY KEY (id),
    UNIQUE INDEX idx_u_week_start_slot (week_start, slot)
) COMMENT 'Discover weekly 큐레이션';

CREATE TABLE IF NOT EXISTS discover_place_popularity (
    place_id BIGINT NOT NULL COMMENT '장소 식별자',
    score BIGINT NOT NULL COMMENT '전체 공개 아카이브의 고유 장소 저장자 수',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '인기도 집계 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '인기도 수정 시각',
    PRIMARY KEY (place_id)
) COMMENT 'Discover 장소 인기도 스냅샷';

CREATE TABLE IF NOT EXISTS discover_popularity_days (
    calculated_date DATE NOT NULL COMMENT '성공한 집계의 KST 날짜',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '집계 일자 기록 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '집계 일자 수정 시각',
    PRIMARY KEY (calculated_date)
) COMMENT 'Discover 인기도 성공 일자';
