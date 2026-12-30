# NOOK-363 지도 핀 그룹과 카드 업종 표시

## 목적

지도 핀은 상위 그룹을 공유하고 카드에서는 확인 가능한 세부 업종을 보여준다.

## 범위

- 지도, 최근 장소, 상세, 외부 검색, 저장 장소 검색, 그룹 장소 목록에 같은 표시 규칙을 적용한다. 공개 공유 응답도 같은 형식을 사용한다.
- 기존 `category`는 유지한다. 앱은 핀에는 `categoryGroup`, 카드에는 새 문자열 필드 `displayCategory`를 사용한다.
- 장소 응답의 베이커리·디저트·브런치는 `CAFE`로 통합한다. 기존 `BAKERY` enum과 Discover 주제 키는 유지한다.
- 대표 장소의 `provider_category`가 비어 있으면 기존 `category`를 사용한다. 경로의 마지막 비어 있지 않은 업종을 표시하고 쉼표는 업종명의 일부로 보존한다.
- 단일 값은 알려진 상위 분류를 제외하고 그대로 표시한다. 세부 업종이 없으면 상위 그룹명, 그룹도 모르면 기타를 표시한다.

| 저장된 업종 | categoryGroup | displayCategory |
| --- | --- | --- |
| 음식점 > 카페 > 베이커리 | CAFE | 베이커리 |
| 음식점 > 일식 | RESTAURANT | 일식 |
| 음식점 | RESTAURANT | 식당 |
| 생활,편의>사진,스튜디오 | ETC | 사진,스튜디오 |
| 없음 | ETC | 기타 |

## 제외 범위

공급자 간 충돌 우선순위, 소실된 경로 재조회, DB 변경 및 앱 화면 수정은 포함하지 않는다.

## 검증

- PlaceCategoryDisplayTest에서 그룹, 경로, 기존 단일 값 및 누락값을 검증한다.
- PlaceMapQueryPersistenceAdapterTest와 PlaceControllerTest에서 저장 경로 전달과 상세·검색 응답을 검증한다.
- 전체 검증은 `./gradlew check --max-workers=3 -Dorg.gradle.jvmargs=-Xmx2g`로 실행한다.
