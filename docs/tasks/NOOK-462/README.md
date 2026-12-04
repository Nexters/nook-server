# NOOK-462 Dev/Live Hikari 고갈 알람 오탐 수정

## 목적 및 성공 기준

일시적인 연결 대기가 정상 복구된 뒤에도 지속 고갈로 판정되는 문제를 수정한다.
정상/복구 시 0, 현재 pending 또는 90% 이상 사용 시 1을 반환하며, 이 상태가
3분 연속 유지된 경우에만 Dev/Live API 고갈 알람이 발화해야 한다.

## 원인

기존 PromQL의 비교 연산은 정상 시계열을 제거한다. Grafana는 최근 10분 범위를
조회한 뒤 `last`로 마지막 비정상 표본을 선택하여, 실제 복구 뒤에도 참을 유지했다.
2026-12-04 01:00:44 KST pending=1은 단일 15초 수집 표본에서만 관측됐고,
다음 표본은 pending=0이었다. 같은 시각 앱 진입 API 요청은 200으로 정상 처리됐다.
그러나 5분 뒤의 기존 Grafana A/B/C 재평가 결과 C=1이었다.
최근 14일 API connection acquisition timeout 증가는 0건이다.
워커의 11월 22일 별도 timeout 11건은 이번 API 알람 수정 대상이 아니다.

## 변경 범위

- `nook_live_hikari_exhausted`, `nook_dev_hikari_exhausted`의 A 쿼리만 instant=true, range=false로 전환.
- `bool` 비교로 정상값도 0으로 유지하고 pending/사용률 조건을 `clamp_max`로 0/1 결합.
- `for: 3m`, 90% 경계, critical 등급, no-data/error 처리 및 B/C 조건은 유지.
- 현재 시점 조건이 3분 연속 유지돼야 한다는 알람 설명으로 수정.

제외: timeout 규칙, API/워커 풀 크기, DB 설정, 앱 코드, DDL, 재시작.
Live 적용 이후 사용자의 추가 요청으로 Dev 고갈 규칙에도 동일 변경을 적용한다.

## 검증

운영 규칙 변경 전에 Grafana `/api/ds/query`로 수정 모델을 평가했다.
실제 장애를 만들거나 테스트 알람을 등록하지 않고 기존 데이터/합성 쿼리만 조회했다.

| 입력 | 최종 C |
| --- | --- |
| 실제 12/4 pending 발생 시점 | 1 |
| 같은 사건에서 복구 5분 뒤 | 0 |
| 정상 (pending=0, active=0, max=5) | 0 |
| 사용률 80% | 0 |
| 사용률 정확히 90% | 1 |
| pending=1 | 1 |
| 두 조건 동시 발생 | 1 |
| max=0, active=0 분모 보호 | 0 |

- YAML은 Ruby Psych로 파싱했다.
- 지속시간 3분 보존 확인. 실제 3분 고갈을 유발하는 운영 부하 시험은 하지 않았다.
- 적용과 저장소 검증 결과는 아래 기록한다.

## 적용 방법과 롤백

기존 운영 파일의 해당 규칙 블록이 로컬 원본과 일치하는지 확인하고,
전체 파일을 provisioning 경로 밖의 `/opt/nook/monitoring/backups/NOOK-462/`에 백업한 뒤
해당 블록만 교체한다. Grafana Admin API의
`POST /api/admin/provisioning/alerting/reload`로 재시작 없이 로드한다.
로드된 규칙을 재조회해 쿼리·instant·range·지속시간을 확인하고 다른 규칙도 비교한다.
실패 시 원본 파일을 복원하고 동일 reload를 실행한다.

공식 reload 문서: https://grafana.com/docs/grafana/latest/developer-resources/api-reference/http-api/api-legacy/admin/

Linear: https://linear.app/nooknook/issue/NOOK-462

## 적용 및 최종 검증 결과

- 2026-12-04 15:01:23 KST: 운영 파일 백업 후 Live 규칙만 적용.
- 백업: `/opt/nook/monitoring/backups/NOOK-462/nook-live-core-alerts.20261204T060123Z.yml`.
- Admin reload HTTP 200 `Alerting config reloaded` 확인.
- 로드된 A 모델은 instant=true/range=false, 0/1 쿼리이며 for=3m 및 활성 상태 확인.
- 다른 알람 정의 34개는 재로드 전후 동일함을 확인.
- 15:01:30 KST 스케줄 평가 결과 state=inactive, alert=Normal, health=ok, lastError=null.
- Grafana health HTTP 200, database=ok. 컨테이너 재시작 0회이며 기존 시작 시각 유지.
- 로컬/운영 YAML 전체 파일 SHA-256 일치:
  `14662b742394cc604c7092c7b58ab1894588e542baf714d56d11e67c6da93e52`.
- `./gradlew check --init-script /tmp/nook-462-no-containers.gradle --no-parallel --max-workers=2`
  성공: Detekt·모듈 의존 방향·테스트 987개, 실패/오류/skip 0.
- 임시 init script로 `**/*MySqlTest*`를 제외했다. 저장소 기본 설정 변경 없음.
  제외 클래스: OnboardingMySqlTest, SavedPlaceSearchMySqlTest, PlaceReprocessingMySqlTest,
  EmptyPlaceCompletionMySqlTest, ParsingExecutionMySqlTest, ParsingSummaryMySqlTest, PostProcessingMySqlTest.
- `git diff --check` 성공. 운영 API/워커·DB 설정은 변경하지 않았다.
- 소스 push·develop 병합·PR 상태는 Linear 이슈와 PR에 별도로 기록한다.
  위 결과는 운영 설정 직접 반영에 대한 검증이며, 소스 병합·배포 성공과 구분한다.

## Dev 추가 적용 (사용자 요청)

- 2026-12-04 15:04:28 KST: Dev 고갈 규칙에도 같은 instant·bool 0/1 변경을 적용.
- 적용 전 Grafana에서 정상·80%·정확히 90%·pending·동시 조건·0 분모 6개 경계 입력 통과.
  현재 Dev 실제 쿼리의 C=0 확인.
- 백업: `/opt/nook/monitoring/backups/NOOK-462/nook-dev-core-alerts.20261204T060428Z.yml`.
- Admin reload HTTP 200, for=3m/instant=true/range=false 및 활성 상태 재조회 확인.
- Live를 포함한 다른 알람 34개가 변경되지 않았고 Grafana health HTTP 200 확인.
- Dev YAML 로컬/서버 SHA-256 일치:
  `29fb5728e7d4766b731b7b6a3f952a39902edfcc568fcdf2b6d6bc64a8abe445`.
- 동일한 Docker/MySQL 제외 조건으로 `check` 재확인 성공. 기존 987개 테스트 결과를 재사용했다.

## 소스 반영

사용자가 Dev/Live 변경의 develop 병합·푸시 및 main 대상 PR 등록을 승인했다.
main 대상 작업 브랜치에는 NOOK-462의 변경만 포함하고, develop에는 해당 작업 커밋만 별도 통합한다.
