# NOOK-440 저장 장소 검색 결과 좌표 제공

## 목적 및 승인 범위

검색 결과 전체에서 가까운 장소끼리 카드 탐색 순서를 구성할 수 있도록 저장 장소 검색 결과에
WGS84 위도·경도를 제공한다. 프론트 요청 두 안 중 좌표 제공 방식을 사용자가 승인했다.
이 작업은 서버 제공 범위이며 프론트의 카드 순서 구성·유지와 실제 모바일 검수는 별도로 필요하다.

- `GET /api/v1/places/saved/search`의 `items[]`에 숫자형 `latitude`, `longitude`를 추가한다.
- DB에 저장된 장소 좌표를 내 장소와 공유 구독 장소 모두 같은 방식으로 전달한다.
- 기존 검색 범위(생활권 포함), 권한·공유 토큰, 정렬·필터, 건수·facet·페이지 처리를 유지한다.
- 기존 `places` 컬럼을 읽으므로 DDL과 외부 provider 호출은 없다.
- API 요청/기존 응답 필드는 유지하고 새 응답 필드만 추가한다.

## 제외 범위

- 서버 근접 탐색 순서 알고리즘·새 정렬 옵션·페이지 전체 재정렬
- 프론트 카드 제스처·핀 전환·탐색 순서 구성 변경
- 데이터 적재/수정, Dev/Live DB 적용, 배포
- NOOK-423의 동일 업장 중복 장소 문제와 NOOK-415의 실제 재처리 QA

## 구현 경로

저장 검색의 기존 SQL projection에 장소 위도·경도를 추가하고 persistence adapter → application view →
presentation response에 전달한다. 저장 좌표 정밀도와 기존 지도/최근 장소 API 계약에 맞춰
BigDecimal을 사용하며 JSON에서는 숫자로 응답한다. 화면 안 지도 핀을 추가로 조회하지 않는다.

## 관찰 가능한 성공 기준

- 검색 결과의 내 장소·공유 장소마다 해당 장소의 위도·경도가 응답에 포함된다.
- 위도/경도 축이 바뀌거나 다른 장소의 값으로 덮이지 않는다.
- 기존 최신순·오래된순·GPS 가까운순, 접근 권한·공유 해제·필터·건수·페이지가 유지된다.
- 응답 추가 필드를 읽지 않는 기존 클라이언트는 기존 방식으로 계속 사용할 수 있다.

## 검증 계획

- 기존 controller의 내 장소/공유 장소 검색 응답 테스트에서 숫자형 좌표를 확인한다.
- persistence adapter의 내 장소/공유 장소 매핑 테스트에서 정밀도와 전달을 확인한다.
- 실제 검색 native SQL을 H2에서 실행해 서로 다른 내 장소/공유 장소의 좌표와 토큰을 확인한다.
- 기존 검색 정렬·권한·페이지 회귀 테스트를 함께 실행한다.
- 개인 검증 기준에 따라 Docker/Testcontainers를 시작하지 않고 임시 Gradle init script로
  `**/*MySqlTest*` 클래스를 제외한 check를 실행한다. 제외 범위와 결과를 아래에 기록한다.

## 프론트 연동 계약

```json
{
  "id": 17,
  "name": "카페 누크",
  "address": "서울 성동구 연무장길 1",
  "category": "카페",
  "categoryGroup": "CAFE",
  "thumbnailUrl": null,
  "latitude": 37.541234,
  "longitude": 127.055678,
  "accessType": "OWNED",
  "shareToken": null
}
```

위 객체는 기존 `success.items[]`의 항목이다. 숫자는 예시이며 실제 저장 장소 좌표를 반환한다.
서버가 돌려주는 검색 결과 순서와 페이지 계약은 그대로다. 페이지로 수집한 결과를 어떤 범위에서
근접 탐색 순서로 구성할지와 추가 로딩 중 기존 카드 순서를 유지하는 처리는 프론트에서 결정·검증한다.
좌표 추가 자체가 앱의 카드 순서를 바꾸지는 않는다.

## 실행 결과

2026-12-10 KST 검증 완료:

- SearchSavedPlacesUseCaseTest·SavedPlaceSearchPersistenceAdapterTest·PlaceArchiveFilterQueryTest·
  PlaceControllerTest 대상 검증 통과. 내 장소/공유 장소 JSON 숫자형 좌표, 실제 native 검색 SQL의
  장소별 좌표·토큰, 기존 정렬·페이지·권한 회귀를 포함한다.
- `./gradlew -Dorg.gradle.jvmargs='-Xmx2g -XX:MaxMetaspaceSize=768m' check
  --init-script /tmp/nook-440-no-containers.gradle --no-parallel --max-workers=2` 성공.
- 테스트 1004개, 실패/오류/skip 0. Detekt·모듈 의존 방향 검사 통과.
- MySQL 컨테이너 테스트 7개 클래스는 제외했다. 컨테이너 테스트까지 포함한 전체 check 통과를
  의미하지 않는다. Docker/Testcontainers는 시작하지 않았다.
- 최초 전체 검사에서 PlaceControllerTest가 LargeClass 제한을 초과해 검색 fixture를
  클래스 밖 공통 함수로 추출했다. 규칙 완화·baseline 추가·억제 없이 수정 후 재검증했다.
- `git diff --check` 통과.
- 실제 모바일·로그인 HTTP 전체 흐름·운영 MySQL 검증과 Dev/Live 배포는 수행하지 않았다.
  프론트 카드 순서 연동은 이 서버 변경만으로 완료되지 않는다.
