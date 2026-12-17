# NOOK-463 Instagram 공유 링크 저장 지원

## 문제와 확인 범위

현재 Instagram URL 판별은 `/p/{shortcode}`·`/reel/{shortcode}`만 허용한다.
`/share/{code}`는 콘텐츠 수집 이전에 UNSUPPORTED_POST_URL로 거절된다.
사용자가 제공한 `https://www.instagram.com/share/Oxy14k5D9`를 읽기 전용 확인한 결과
Instagram이 `/reel/DgOehijOWre/`로 302 응답했다. 사용자 승인에 따라 이 주소 해석을 서버에 추가한다.

12/5 특정 사용자의 HTTP 400 23건에서 실제 URL·상세 errorCode는 보존되지 않았다.
이 변경은 확인된 `/share/` 미지원 범위를 해결하며, 해당 과거 23건 모두의 원인을 확정하는 것은 아니다.

## 승인된 구현 계획 및 성공 기준

- POST /api/v1/posts가 `/share/{code}`를 받으면 일반 게시물·릴스 URL로 해석한 뒤 기존 저장 흐름에 전달한다.
- 해석된 일반 주소를 DB canonicalUrl로 저장해 이후 비동기 수집도 기존 방식으로 처리한다.
- 일반 링크·서로 다른 공유 링크가 같은 shortcode를 가리키면 기존 PostSource 기반 중복 조회/재사용을 유지한다.
- 기존 일반 게시물·릴스 URL은 추가 HTTP 요청 없이 처리한다.
- 아카이브 소유권 검증 후 주소를 해석하고, DB 쓰기는 해석 완료 후 기존 짧은 트랜잭션에서 실행한다.
- HTTP 요청/응답 필드, 기존 비공개 판별과 오류 코드 체계, 메모/아카이브 소속 및 분석 기록은 유지한다.

## 구현

Application의 PostUrlResolver 포트와 InstagramShareUrlResolver adapter를 추가하고
CreatePostUseCase에 주입한다. PostSourceResolver와 domain 모델은 변경하지 않는다.
기본 identity 구현은 기존 내부 호출/테스트 호환을 유지하며 운영 조립은 Instagram adapter를 명시적으로 주입한다.

공유 주소만 GET으로 조회한다. 자동 리다이렉트를 끈 JDK HTTP client로 응답 Location을 직접 검사하며
일반 게시물·릴스 주소를 찾으면 해당 콘텐츠를 다시 GET하지 않고 정규화된 주소를 반환한다.

- HTTPS instagram.com/www.instagram.com만 허용하고 실제 공유 요청은 고정 www.instagram.com origin을 사용한다.
- user info·명시적 포트·유사 도메인·잘못된 공유 경로는 조회하지 않는다.
- 콘텐츠 경로 또는 다음 공유 경로를 매번 검증한다. 외부 도메인·로그인·stories 등의 주소를 따라가지 않는다.
- 추적 query/fragment를 제거하고 동일 공유 경로 순환을 검출한다. 공유 주소 조회는 최대 3회다.
- 연결 제한 2초, 요청 응답 제한 3초. 시간 초과는 기존 POST_CONTENT_PROVIDER_TIMEOUT,
  연결/429/5xx 등은 POST_CONTENT_PROVIDER_ERROR, 404/410은 POST_CONTENT_NOT_FOUND로 분류한다.
- Location 누락·비지원 목적지·로그인 HTML 응답·순환/과다 이동은 기존 UNSUPPORTED_POST_URL로 거절한다.
- 최종 주소의 긴 private shortcode는 기존 PRIVATE_POST 정책으로 처리한다.

## 범위 및 제외 범위

프론트 요청 형식과 DB 스키마 변경은 없다. `.http` 공유 URL 예시와 OpenAPI URL 설명을 갱신한다.
프론트 오류 UI 개선, HTML/JavaScript 안의 링크 해석, Instagram 로그인·비공개 콘텐츠 접근,
기존 게시물 일괄 재처리, 데이터 수정, 배포는 포함하지 않는다.

## 검증

- HTTP mock 기반 301/302/303/307/308, 상대 경로, tracking 제거, 일반 URL 무요청,
  외부/credentials/port/HTTP 거절, 3회 제한·순환, 비공개·누락·404/410·429/5xx·timeout 검증.
- 실제 Instagram URL 판별 adapter와 CreatePostUseCase를 연결하고 일반/복수 공유 주소를
  어느 순서로 저장해도 같은 source를 한 번만 생성하며 일반 canonicalUrl을 보존하는지 검증.
- 그룹 소유권 확인 이전 주소 해석 금지 및 해석 실패 시 후속 조회/저장 금지 검증.
- 임시 init script로 MySQL 컨테이너 테스트를 제외한 check에서 기존 저장·재사용·파싱 회귀 검증.
- Docker/Testcontainers·실제 저장/DB 변경·콘텐츠 수집 provider 실호출·브라우저는 실행하지 않는다.

## 실행 결과

- 2026-12-17 KST, 운영과 동일한 `InstagramContentConfig` bean factory의 resolver로 제공된 공유 링크를
  실제 GET하여 `https://www.instagram.com/reel/DgOehijOWre/` 반환을 확인했다.
  인증된 저장 API 호출·DB 저장·비동기 콘텐츠 수집·모바일 화면 검증은 수행하지 않았다.
- `./gradlew -Dorg.gradle.jvmargs='-Xmx2g -XX:MaxMetaspaceSize=768m' check
  --init-script /tmp/nook-463-no-containers.gradle --no-parallel --max-workers=2` 성공.
  임시 init script는 `Test` task에서 `**/*MySqlTest*`만 제외한다.
  실행 대상 1,018개 테스트 실패 0건이며 Detekt와 모듈 의존 검사도 통과했다.
- 제외한 7개 클래스: PostProcessingMySqlTest, ParsingSummaryMySqlTest, ParsingExecutionMySqlTest,
  EmptyPlaceCompletionMySqlTest, PlaceReprocessingMySqlTest, SavedPlaceSearchMySqlTest,
  OnboardingMySqlTest. 따라서 컨테이너 테스트까지 포함한 전체 check 통과를 의미하지 않는다.
- 첫 check에서 기존 `NookApiApplicationContextTest`의 Prometheus histogram bucket 검사 1건이 실패했다.
  해당 클래스 분리 실행과 동일 check 재실행에서는 모두 통과했다. 해당 테스트/설정은 변경하지 않았으며
  최초 실패 원인은 확정하지 않았다.
- `git diff --check` 통과. DB 스키마 변경 및 배포는 없다.

## 후속 작업: 저장 실패 진단 로그

### 목적과 승인된 범위

공유 링크 지원과 별개로, 이슈 댓글에서 요청한 저장 실패 사유의 운영 추적을 보완한다.
사용자가 HTTP 400의 오류 코드와 URL 유형 기록 계획을 확인하고 구현을 승인했다.
기존 `/share/` 지원 코드는 main/운영에 반영된 상태를 기준으로 한다.

- `POST /api/v1/posts`의 기존 요청 완료 로그에 실패 응답의 `response.error_code`와
  `post.url_type`을 추가한다. 기존 `request.id`, HTTP 상태, 사용자 문맥을 함께 활용한다.
- URL 유형은 `share`, `p`, `reel`, `other`, `unknown` 중 하나다. Instagram 호스트의 첫 경로를
  분류하는 진단용 값이며 URL의 유효성·접근 가능성 판정을 대신하지 않는다.
- RequestBodyAdvice가 역직렬화 직후, Bean Validation 전에 유형만 요청 attribute로 보관한다.
  URL 누락·읽을 수 없는 JSON·역직렬화 실패 등은 `unknown`으로 기록한다.
- ResponseBodyAdvice가 실제 ApiResponse의 오류 코드를 요청 attribute에 보관한다.
  HTTP 400뿐 아니라 이 경로의 다른 실패 응답에도 같은 진단 필드를 제공한다.
- 기존 필터가 HTTP 400 이상인 저장 요청에만 두 필드를 MDC로 옮겨 로그를 남긴다.
  성공 응답과 다른 endpoint에는 추가하지 않는다. HTTP 로깅이 꺼져도 advice가 MDC를 변경하지 않는다.
- 전체 Instagram URL·query·fragment·본문·메모를 새 로그에 남기지 않는다. 저장 endpoint는
  본문 로그 옵션이 켜져 있어도 요청/응답 본문을 기록하지 않는다. 다른 endpoint의 본문 정책은 유지한다.
- 요청·응답 본문 재파싱, 별도 HTTP 요청, DB/DDL 변경, 공개 API 계약 변경은 없다.

### 성공 기준과 검증

실제 MVC 역직렬화·입력 검증·전역 오류 응답과 요청 로그 필터를 연결해 다음을 확인한다.

- URL 유형 분류와 실제 오류 코드, 기존 request ID 및 HTTP 상태가 같은 로그에 남는다.
- 비공개 게시물 오류 및 입력 검증 오류의 응답을 유지한다.
- 읽을 수 없는 JSON 등은 오류 코드와 `unknown`을 남긴다.
- 실패 다음 성공/다른 endpoint/잘못된 JSON 요청에서 이전 진단값이 섞이지 않는다.
- 본문 로그 설정과 무관하게 URL·추적 파라미터·fragment·메모가 진단 로그에 노출되지 않는다.
- MySQL 컨테이너 테스트를 제외한 check로 정적 분석·단위/H2 테스트·모듈 의존 방향을 검증한다.

### 후속 작업 실행 결과

- 2026-12-17 KST, 신규 MVC/로그 통합 테스트 7개 통과.
- `./gradlew -Dorg.gradle.jvmargs='-Xmx2g -XX:MaxMetaspaceSize=768m' check
  --init-script /tmp/nook-463-no-containers.gradle --no-parallel --max-workers=2` 성공.
  위에 명시한 MySQL 컨테이너 테스트 7개 클래스를 제외한 실행 대상 1,025개 테스트 실패 0건.
  Detekt·모듈 의존 검사도 통과했다. 일부 테스트를 제외한 결과이며 전체 check 통과를 의미하지 않는다.
- `git diff --check` 통과. Docker·브라우저·실제 DB·외부 provider 호출은 수행하지 않았다.
- 이번 후속 변경의 원격 푸시·PR·운영 배포는 아직 수행하지 않았다.
