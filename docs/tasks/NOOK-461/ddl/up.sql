-- MySQL 8.4. Add reference data only; existing business tables are unchanged.
-- Repeated execution preserves existing tables and rows. No foreign keys.
CREATE TABLE IF NOT EXISTS geodata_railway_stations (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '역 원본 기록 식별자',
    source_dataset VARCHAR(64) NOT NULL COMMENT '원본 데이터셋 구분',
    source_snapshot DATE NOT NULL COMMENT '원본 파일 기준일',
    source_row_number INT NOT NULL COMMENT '원본 엑셀 행 번호',
    station_code VARCHAR(32) NOT NULL COMMENT '원본 역번호; 노선별 중복 가능',
    name VARCHAR(150) NOT NULL COMMENT '부역명을 포함한 원본 역명',
    search_name VARCHAR(150) NOT NULL COMMENT '공백과 괄호 부역명을 제외한 역명',
    line_code VARCHAR(64) NOT NULL COMMENT '원본 노선번호',
    line_name VARCHAR(150) NOT NULL COMMENT '원본 노선명',
    operator_name VARCHAR(150) NOT NULL COMMENT '원본 운영기관명',
    address VARCHAR(500) NOT NULL COMMENT '원본 도로명주소',
    latitude DECIMAL(18,14) NOT NULL COMMENT '원본 역 위도',
    longitude DECIMAL(18,14) NOT NULL COMMENT '원본 역 경도',
    source_date_text VARCHAR(32) NULL COMMENT '행별 원본 데이터기준일자; 오류값도 보존',
    source_record JSON NOT NULL COMMENT '전체 원본 필드',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY idx_u_source_dataset_source_snapshot_source_row_number (source_dataset, source_snapshot, source_row_number),
    KEY idx_search_name (search_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='공공데이터 도시광역철도 노선별 역명 및 좌표';

CREATE TABLE IF NOT EXISTS geodata_administrative_areas (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '행정구역 원본 기록 식별자',
    source_dataset VARCHAR(64) NOT NULL COMMENT '원본 데이터셋 구분',
    source_snapshot DATE NOT NULL COMMENT '경계 기준일',
    area_level VARCHAR(16) NOT NULL COMMENT 'sido, sigungu, dong 중 하나; dong은 행정동',
    area_code VARCHAR(8) NOT NULL COMMENT 'SGIS 센서스 행정구역 코드; 행안부 코드와 다름',
    parent_code VARCHAR(8) NULL COMMENT '동일 SGIS 체계 상위 행정구역 코드',
    name VARCHAR(100) NOT NULL COMMENT '원본 행정구역 이름',
    full_name VARCHAR(255) NOT NULL COMMENT '상위 구역을 포함한 행정구역 이름',
    latitude DECIMAL(18,14) NOT NULL COMMENT '경계 내부 대표점 위도; 생활권 중심이 아님',
    longitude DECIMAL(18,14) NOT NULL COMMENT '경계 내부 대표점 경도; 생활권 중심이 아님',
    boundary_wkb_gzip LONGBLOB NOT NULL COMMENT '전체 WGS84 경계 WKB의 gzip; 원본 도형 단순화 없음',
    source_properties JSON NOT NULL COMMENT '출처 코드와 대표점 산출 방식 등 원본 속성',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY idx_u_source_dataset_source_snapshot_area_level_area_code (source_dataset, source_snapshot, area_level, area_code),
    KEY idx_name (name),
    KEY idx_parent_code (parent_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='공공데이터 SGIS 행정구역 이름과 경계';


CREATE TABLE IF NOT EXISTS geodata_administrative_area_parts (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '검색용 경계 조각 식별자',
    area_id BIGINT NOT NULL COMMENT 'geodata_administrative_areas 식별자; 물리 FK 없음',
    part_number INT NOT NULL COMMENT '구역 내 경계 조각 순번',
    boundary POLYGON NOT NULL SRID 4326 COMMENT '전체 경계를 단순화 없이 분할한 검색용 도형',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 시각',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정 시각',
    PRIMARY KEY (id),
    UNIQUE KEY idx_u_area_id_part_number (area_id, part_number),
    SPATIAL KEY idx_boundary (boundary)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='메모리 한도를 제한한 행정경계 공간검색 조각';
