# NOOK-461 생활권 이름으로 저장 장소 검색

## 목적과 성공 기준

역명 검색 시 주소에 역명이 없는 주변 저장 장소를 포함하고, 행정구역 검색은 경계 안의 저장 장소를
조회한다. 기존 API 필드·정렬·소유/공유 권한·건수·페이지네이션을 유지한다.
Dev에만 원본 기준 데이터와 검색용 경계를 적재하며, Live의 데이터·기능은 활성화하지 않는다.

## 승인 범위와 결정 사항

- 사용자 승인: 공공데이터 확보, Dev DB 적재, 이어서 검색 로직 구현.
- 정렬 선택: **기존 최신순·오래된순·가까운순 요청을 존중하고 검색 범위만 확대**.
  가까운순의 기준은 기존 사용자 GPS이며 역 중심까지 거리로 바꾸지 않는다. 프론트는 변경하지 않는다.
- 반경: 사용자 선택으로 **1.5km 확정**. application·infrastructure·Dev profile·환경 예제의 기본값을 1500m로 통일.
  `PLACE_SAVED_SEARCH_RADIUS_METERS`로 변경할 수 있다. 실제 관련도 검증이나 정책 확정으로 표현하지 않는다.
- Dev 실제 활성 저장 장소 중 역 좌표에서 1km/1.5km 이내인 고유 장소 수:
  군자 12/12, 합정 38/71, 동대문 5/17. 전체 Dev 데이터의 비교이며 사용자별 결과나 관련도 정답은 아니다.
- 환승 노선 좌표는 모든 좌표 쌍이 500m 이내일 때 평균 좌표로 묶는다.
  멀리 떨어진 동명 역은 임의 선택/GPS 추정 없이 기존 문자 검색으로 돌린다.
- 시·군·구·도 이름이 실제 행정구역과 일치하면 먼저 처리한다. 명동·서면처럼 동·면으로 끝나는 역 이름은
  역명과 역명+역이 같은 결과가 되도록 역 조회를 우선하며, 일치하는 행정구역이 없는 오이도도 역으로 조회한다. 역명이 없는 지역은 유일하게 일치하는
  행정동·읍·면 이름/별칭을 경계로 조회한다. 동명 지역이 여러 곳이면 기존 문자 검색으로 돌린다.
  공식 전체 이름으로 지역을 특정할 수도 있다. 별도 상권·생활권 중심을 임의 생성하지 않는다.

## 데이터

- 철도 포털 원본: `전체_도시철도역사정보_20260630.xlsx`, 노선별 역 기록 1,099개.
  https://data.kric.go.kr/rips/M_01_01/detail.do?id=32
- SGIS 경계: **2025-06-30 기준**, 시도 17·시군구 252·행정동 3,559개. 법정동 경계와 다르다.
  https://www.data.go.kr/data/15129688/fileData.do
- SGIS 코드는 행정안전부 코드와 동일하다고 가정하지 않는다.
- 역의 부역명·운영기관·노선·원문 필드와 기준일 오류 13건도 원본 JSON/문자열로 보존한다.
- 행정구역 대표 좌표는 경계 내부에서 계산한 점이며 생활권 중심이 아니다.
- 원본 출처·파일 SHA-256은 `source-manifest.json`, 실제 데이터 파일은 로컬 확보 폴더에 보관한다.

## 저장 구조와 import

- `geodata_railway_stations`: 역명·검색명·노선·운영기관·좌표·원본 필드.
- `geodata_administrative_areas`: SGIS 코드·이름·상위 코드·대표점·전체 경계의 gzip WKB.
- `geodata_administrative_area_parts`: 단순화 없이 분할한 공간검색용 경계. 조각당 최대 2,000개 좌표.
- 전체 WKB를 압축해 손실 없이 보존하고, 조각들의 면적 합을 원본 면적과 비교한다.
- 테이블·칼럼 COMMENT, 감사 칼럼, 명시적 유니크/일반/공간 인덱스가 있으며 물리 FK는 만들지 않는다.
- `ddl/up.sql`은 테이블이 없을 때 생성한다. 기존 테이블 정의를 자동 덮어쓰지 않는다.
  `ddl/rollback.sql`은 이 세 기준 테이블을 삭제하므로 별도 롤백 승인 후에만 실행한다.
- `scripts/import_geodata.py`는 확인한 Dev endpoint만 허용하며 기존 env에서 자격증명을 읽고 출력하지 않는다.
  파일 hash를 확인하고 기존 동일 snapshot/행의 중복 적재를 방지한다. 100개 조각 단위로 커밋한다.
- 전체 snapshot의 모든 구역과 조각이 완료된 뒤에만 `snapshot_ready`를 설정한다.
  불완전 snapshot은 지역 해석에 사용하지 않는다. 신규 버전 도중 동명 지역을 하나로 오인하지 않게 한다.

## 검색 흐름

1. 공개 계약은 기존 `GET /api/v1/places/saved/search`를 유지한다.
2. 순수 application resolver가 역/행정구역 검색 범위를 결정한다.
3. infrastructure는 사용자 북마크의 장소 ID를 반경 또는 경계 조각의 공간 연산으로 필터링한다.
4. 기존 저장 장소 SQL에 같은 후보 집합을 전달해 목록·전체 건수·아카이브별 건수를 계산한다.
   소유·구독·공유 해제/만료·삭제된 게시물의 접근 조건은 기존 SQL을 그대로 적용한다.
5. 알려진 지역에 후보가 없으면 0건을 반환하며 문자 검색으로 재확대하지 않는다.
   지역을 특정하지 못한 경우에만 기존 장소명·주소·메모·카테고리·태그 검색을 사용한다.
6. 기본 feature flag는 false이며 Dev profile만 true다. Live는 DDL/데이터 적용 및 별도 승인 전까지 비활성이다.

검색 후보는 현재 사용자 북마크의 ID만 읽고, 실제 반환 권한은 기존 쿼리에서 다시 제한한다.
후보 ID 집합은 페이지 제한 전에 결정하므로 페이지 밖의 지역 장소도 검색 건수에 반영된다.
별도 외부 provider 호출이나 긴 쓰기 트랜잭션은 검색 경로에 없다.

## Dev 적용 중 발생한 문제

- 최초 전체 MULTIPOLYGON 직접 적재에서 큰 도형(전라남도 WKB 약 41MB)의 전송/파싱 문제가 발생했다.
- 분할 전송으로 packet 문제를 피한 뒤에도 MySQL의 768MB cgroup 메모리 한도로 OOM이 발생했고,
  2026-12-04 17:13:50 KST Dev DB가 1회 자동 재시작했다. 기존 비즈니스 데이터 변경은 없다.
- DB/API healthy·UP 복구를 확인했다. 같은 방식의 재시도 대신 전체 경계는 압축 BLOB으로 보존하고,
  공간 검색은 작은 조각으로 분할하는 구조로 변경했다. 메모리 설정·Live는 변경하지 않았다.
- 당시 신규 행정구역 테이블이 0건임을 확인한 뒤, 생성 직후의 빈 테이블에서 공간 인덱스/컬럼을
  압축 WKB 컬럼으로 전환했다. 최종 재생성용 DDL은 `ddl/up.sql`에 일치시켰다.

## 검증

- 순수 resolver: 군자/군자역, 환승 노선 평균, 동명 역·지역 모호함, 명시 행정구역 우선, 반경 설정.
- H2 쿼리: 주소 불일치 장소 포함, 개인/공유/비공개 접근, 그룹 필터·건수·facet·기존 GPS 정렬,
  알려진 지역 0건 시 문자 검색으로 재확대하지 않는 동작.
- Dev MySQL의 실제 기준 데이터와 연결 단위 임시 비즈니스 테이블로 공간 검색 및 기존 SQL을 검증한다.
  임시 테이블은 연결 종료 시 사라진다. 실제 사용자 게시물·아카이브는 변경하지 않는다.
  검증 소스는 `verification/SavedPlaceGeographicDevVerificationTest.kt`에 보관하며 기본 테스트에 포함하지 않는다.
- MySQL 임시 테이블은 같은 SQL에서 재참조할 수 없어 검증 시 각 참조마다 연결 단위 임시 복사본을 만들어 동일 fixture를 읽는다.
  운영 쿼리 자체를 이 제약 때문에 변경하지 않는다.
- Docker/Testcontainers를 시작하지 않으며 임시 init script로 `**/*MySqlTest*` 7개 클래스를 제외해 check를 실행한다.

## 최종 실행 결과 (2026-12-04)

- Dev DB `1.201.120.75:3806/nook`, MySQL 8.4.11. 실행자 백도현의 요청으로 Codex가 적용.
- 17:35 KST 최종 데이터 검증: 역 1,099건, 시도 17·시군구 252·행정동 3,559건,
  검색 경계 조각 58,365건. 모든 지역 import_complete/snapshot_ready 확인.
- 모든 경계 조각 SRID 4326, 최대 도형 32,017 byte. 원본 압축 경계 SHA-256 불일치 0,
  참조 없는 조각 0, 부모별 조각 수 불일치 0, 물리 FK 0. 상세 결과는 `dev-data-verification.json`.
- importer 재실행 시 역 원문 전체 동일 및 행정경계 무결성을 확인한 뒤 이미 적재된 데이터로 판정.
  중복 행이나 검색용 조각을 추가하지 않았다. `verification/import-repeat-result.txt` 참조.
- 실제 Dev MySQL의 참조 데이터와 연결 단위 임시 fixture로 검증 성공:
  군자/군자역, 반경 1km/1.5km 경계, 주소 불일치 장소 포함, 최신순·오래된순·GPS 가까운순,
  공유/비공개/해제 접근, groupId 필터, 전체 건수·facet·페이지 분리, 동대문구 도형 검색,
  동명 지역 fallback 및 기능 비활성. `verification/dev-search-result.txt` 참조.
- 공간 point의 축 순서는 실제 MySQL 검증에서 확인해 longitude/latitude 순서로 교정했다.
- `./gradlew check --init-script /tmp/nook-461-no-containers.gradle --no-parallel --max-workers=2`:
  테스트 1002개, 실패 0, 오류 0, skip 0.
  Detekt·모듈 의존 검사 통과. MySQL 컨테이너 테스트 7개 클래스는 제외했다.
- source hash·CSV/GeoJSON 구조·Python importer syntax 및 `git diff --check` 확인.
- API HTTP/security의 새 기능 전체 흐름과 실제 모바일 화면은 미검증. Dev API 새 코드 배포와 health·설정·OpenAPI 계약 확인은 완료했다.
  이 시점의 Live 미반영 상태 이후 진행 내역은 아래 Live 적용 기록을 따른다.
- 데이터 적재·로컬 구현 검증 완료. 사용자가 1.5km를 선택해 기본값을 갱신했고 develop 반영·Dev 배포를 완료했다.

## 수동 재검증

새로운 Python 가상환경에 `scripts/requirements.txt`를 설치하고, 기존 env 파일과 수집한 데이터 폴더를
`scripts/import_geodata.py --env-file ... --data-dir ...`에 전달한다. 자격증명을 스크립트나 로그에 쓰지 않는다.
기존 snapshot 재실행은 hash·원문·건수를 확인하며 중복 적재를 하지 않는다. 새 데이터 기준일을 도입할 때는
원본 manifest와 importer의 snapshot 상수를 함께 검토해야 한다. 자동 정기 갱신은 구현하지 않았다.

Dev SQL 검증 소스는 `verification/SavedPlaceGeographicDevVerificationTest.kt`다.
임시 Gradle init script에서 infrastructure의 test source에 이 디렉터리를 추가하고 해당 테스트만 실행한다.
기존 env의 DB_URL/DB_USERNAME/DB_PASSWORD를 프로세스 메모리에서 각각
NOOK_461_DEV_URL/NOOK_461_DEV_USER/NOOK_461_DEV_PASSWORD 환경변수로 전달한다.
테스트는 Dev 주소를 검증하고 연결 단위 임시 테이블만 수정한다. 기본 test source에 추가하지 않는다.

## 1.5km Dev 배포 확인

- 사용자 선택으로 기본 반경 1500m 확정. 기본값을 사용하는 실제 Dev SQL 재검증에서도
  1km 밖·1.5km 안의 fixture가 포함됨을 확인했다.
- develop 코드 병합 `d02a80c6`, 원격 반영 및 병합 후 컨테이너 MySQL 제외 check 통과.
  최초 통합 check의 Gradle daemon 512MiB heap 부족은 CLI에서 heap 2GiB로 올려 재실행해 해결했다.
  저장소 Gradle 설정은 변경하지 않았다.
- [자동 Dev 배포](https://github.com/Nexters/nook-server/actions/runs/47306284117) 성공.
  API·worker 모두 `dev-520-d02a80c6` 이미지이며 healthy, health HTTP 200/UP 확인.
- 실제 Dev API 컨테이너: SPRING_PROFILES_ACTIVE=dev,
  PLACE_SAVED_SEARCH_GEOGRAPHIC_ENABLED=true, PLACE_SAVED_SEARCH_RADIUS_METERS=1500.
- 배포된 OpenAPI에서도 검색 endpoint 및 query/groupId/page/size/sort/latitude/longitude 계약 유지 확인.
- 로그인 사용자로 새 검색 endpoint를 호출하는 전체 흐름·모바일 화면은 미검증.
  실제 검색 SQL 검증과 배포/설정 확인을 구분한다.
- 이후 main 대상 PR 및 Live 데이터 적용은 아래 기록을 따른다.

## Live 적용 기록 (2026-12-04)

- 사용자 승인: “그럼 피알 올리고 라이브 반영 하자.” 실행자: 백도현의 요청으로 Codex가 적용.
- [main 대상 PR #270](https://github.com/Nexters/nook-server/pull/270) 생성. 최초 코드 CI의
  `./gradlew check`와 Admin Web 검사 통과. 로컬 컨테이너 제외 검증과 GitHub CI 결과를 구분한다.
- Live RDS `nook-live-mysql.cj6sgwcosrho.ap-northeast-2.rds.amazonaws.com:3306/nook`, MySQL 8.4.8.
  사전 조회에서 geodata 테이블이 없음을 확인한 뒤 `ddl/up.sql`의 신규 참조 테이블 3개만 생성했다.
- 18:49~19:11 KST 데이터 적재. Dev 전용 CLI의 주소 제한은 유지하고, 승인된 Live 연결에서
  동일 importer의 manifest/hash 검사와 적재 함수를 호출했다. 자격증명은 기존 env에서 메모리로 읽었다.
- 처음부터 압축 원본·작은 경계 조각 방식으로 적용했다. 역 1,099건, 시도 17·시군구 252·행정동 3,559건,
  조각 58,365건 적재. 전체 import_complete 및 snapshot_ready 확인.
- 원본 압축 경계 hash 불일치 0, 참조 없는 조각 0, 부모별 조각 수 불일치 0, 물리 FK 0.
  모든 조각 SRID 4326, 최대 도형 32,017 byte. 군자 역 좌표·동대문구 내부점·1km 밖/1.5km 안 거리 샘플 확인.
  상세 SQL·최종 검증 시각은 `verification/live-data-verification.json`에 기록했다.
- 적재 전후 DB uptime 증가, Live API·worker healthy 및 공개 health UP 확인. 업무 테이블 데이터는 수정하지 않았다.
- 데이터 준비를 확인한 뒤 Live API `.env`에 geographic-enabled=true, radius-meters=1500을 설정했다.
  새 이미지 배포가 이 설정을 읽는다. 최종 배포 이미지·health 결과는 PR 본문과 Linear에 기록한다.
- 로그인 사용자의 HTTP 검색 전체 흐름과 실제 모바일 화면은 검증하지 않았다.
