# NOOK-457 OpenAI 종료 모델 교체

## 목적과 성공 기준

2026-12-11 종료되는 GPT-5 nano/mini를 지원되는 모델로 바꾼다.
요청 모델은 역할별로 분리하고, 기존 Responses API·엄격 JSON 스키마·이미지 인덱스·반환 타입을 유지한다.
지원하지 않는 reasoning effort를 전송하지 않으며, API/worker/batch 및 환경 예제의 활성 기본값에
종료 모델이 남지 않아야 한다. 실제 파싱 품질·비용·지연 검증과 운영 반영은 별도로 확인한다.

## 공식 근거 (2026-12-04 조회)

- [종료 공지](https://developers.openai.com/api/docs/deprecations#upcoming-deprecations):
  GPT-5 nano 및 2025-08-07 스냅샷 → GPT-6 Luna,
  GPT-5 mini 및 2025-08-07 스냅샷 → GPT-6.1 Terra.
- [Luna 모델](https://developers.openai.com/api/docs/models/gpt-6-luna),
  [Terra 모델](https://developers.openai.com/api/docs/models/gpt-6.1-terra):
  Responses, Structured Outputs 및 이미지 입력 지원. reasoning effort는
  none/low/medium/high/xhigh/max이며 minimal은 지원 목록에 없다.
- [GPT-6 이전 가이드](https://developers.openai.com/api/docs/guides/latest-model/gpt-6-astra.md#migration-quickstart):
  기존 minimal 요청은 low에서 시작해 대표 작업으로 비교하라고 안내한다.

## 범위

| 용도 | 기존 | 변경 |
| --- | --- | --- |
| 게시물 제목 추론·선택, 표지 제목 선택, 장소 후보 선택, 장소 태그 | gpt-5-nano | gpt-6-luna |
| 본문·전사문에서 장소 단서 추출 | gpt-5-mini | gpt-6.1-terra |
| 이미지 텍스트 전사 | gpt-5-mini | gpt-6.1-terra |

- `OpenAiProperties`의 3개 기본 모델과 API/worker/batch YAML의 기존 모델 기본값 교체.
- `.env.example`, `ops/live-runtime/env.example`의 활성 예제 교체.
- 4개 Responses 요청 구성의 reasoning effort minimal → low.
- 기존 요청 테스트에서 모델 역할·low·엄격 스키마·이미지 high detail·전역 인덱스·응답 해석을 검증.
- 명시적인 placeClueModel override가 유지되는 회귀 테스트 추가.
- 과거 비용/사용량 테스트의 구 모델명은 이력 데이터 호환 검증이므로 유지한다.

제외: 프롬프트·출력 스키마 변경, 토큰 예산/timeout 임의 확대, 기능 추가, 과거 결과 재처리,
비용 계산 체계 변경, DB/DDL/API 계약 변경. Live 반영은 Dev 검증 후 별도 진행한다.

## 현재 환경 점검

2026-12-04 읽기 전용 조회 결과:

- Live API·worker: 별도 OpenAI 모델 환경변수가 없으며 기본값 사용.
  `/opt/nook/live/.env`, `/opt/nook/live-worker/.env`에도 모델 override 없음.
- Dev API·worker: 컨테이너와 `/opt/nook/api/.env`, `/opt/nook/dev-worker/.env`에
  `OPENAI_MODEL=gpt-5-nano`가 명시돼 있다. 새 이미지와 함께 이 값을 gpt-6-luna로 바꿔야 한다.
- Dev/Live worker의 기존 API 키로 `GET /v1/models/gpt-6-luna`,
  `GET /v1/models/gpt-6.1-terra`가 각각 HTTP 200 및 동일 모델 ID를 반환했다.
  이는 조회 가능 여부 확인이며 추론 성공·데이터 품질 검증은 아니다.
- 이후 승인받은 Dev worker 키로 실제 Responses 요청 7종을 검증했다(아래 결과). 실제 게시물 재처리는 수행하지 않았다.

## 비용 영향

[공식 Standard 가격표](https://developers.openai.com/api/docs/pricing)의 1M token당 USD 기준.
신규 모델은 272K 이하 short context 기준이며 캐시 쓰기·이미지 토큰·reasoning 토큰 등
실제 사용량 변화는 별도 반영해야 한다.

| 모델 | 입력 | 출력 | 캐시 입력 |
| --- | --- | --- | --- |
| gpt-5-nano | 0.05 | 0.40 | 0.005 |
| gpt-6-luna | 0.10 | 0.50 | 0.01 |
| gpt-5-mini | 0.25 | 2.00 | 0.025 |
| gpt-6.1-terra | 1.00 | 5.00 | 0.05 |

같은 비캐시 토큰 수라면 nano→Luna는 입력 2배·출력 1.25배,
mini→Terra는 입력 4배·출력 2.5배다. 실제 요청 지연과 토큰 사용량은 아래 표에 기록했다. 기존 모델과의 품질·비용 비교 실험은 수행하지 않았다.
현재 `OpenAiBillingSource`는 OpenAI Costs API의 실제 line item을 읽으므로 모델별 단가를
새로 하드코딩하지 않는다. 사용량 기록도 응답 모델 ID를 그대로 보관한다.

## 배포 전 실제 검증 절차

1. 새 코드로 Dev 이미지를 준비하고 Dev API·worker의 OPENAI_MODEL override를 교체한다.
   구 이미지는 minimal을 보내므로 모델 환경변수만 먼저 바꾸지 않는다.
2. 알려진 정답이 있는 본문 전용·이미지 포함·다중 장소·태그·제목 사례를 선정한다.
   개발 테스트 계정에서 각각 한 번 저장/처리해 기존 결과와 비교한다.
3. 요청 모델이 Luna/Terra인지, HTTP 200, 응답 completed, strict JSON 출력 및
   각 이미지의 전역 인덱스 보존을 확인한다. 특히 표지 제목 300·최종 제목 800 등
   기존 max_output_tokens에서 reasoning 토큰 소비로 출력이 잘리지 않는지 점검한다.
4. 장소 정답·잘못 추가한 장소/태그·제목 길이를 비교하고 소요 시간·input/output/reasoning/cache token을
   기록한다. 30초 provider timeout 및 기존 재시도/처리 예산 안에서 성공해야 한다.
5. 비용·품질·지연을 검토한 뒤 Live API·worker를 동일 코드로 반영한다.
   명시적 구 모델 설정이 없는지 확인하고 실제 호출·사용량 로그에서 구 모델 호출 잔존 여부를 확인한다.

실제 검증 전에는 품질 동등·비용 절감·종료 대응 완료로 표현하지 않는다.
12/11 이후 구 모델 롤백은 사용할 수 없으므로 지원 모델로 복구해야 한다.

## 검증 결과

- OpenAI 요청 어댑터 테스트 15개 통과(설정 override 회귀 1개 추가).
- `./gradlew check --init-script /tmp/nook-457-no-containers.gradle --no-parallel --max-workers=2`
  성공: 테스트 988개, 실패/오류/skip 0. Detekt·모듈 의존 검사 통과.
- 임시 init script로 `**/*MySqlTest*`를 제외했으며 저장소 기본 테스트 설정은 변경하지 않았다.
  제외: OnboardingMySqlTest, SavedPlaceSearchMySqlTest, PlaceReprocessingMySqlTest,
  EmptyPlaceCompletionMySqlTest, ParsingExecutionMySqlTest, ParsingSummaryMySqlTest, PostProcessingMySqlTest.
- 최초 check에서 추가한 테스트의 긴 assert 문장이 Detekt 포맷에 걸렸다.
  결과를 변수로 분리해 수정하고 check를 재실행해 성공했다.
- 활성 main 소스·YAML·환경 예제에 gpt-5-nano/gpt-5-mini 및 minimal 요청이 남지 않음을 검색으로 확인.
- `git diff --check` 통과.
- Dev/Live 모델 조회 HTTP 200.
- 2026-12-04 Dev worker의 기존 키와 실제 어댑터 직렬화 요청으로 Responses 7종 호출.
  모두 HTTP 200/completed, strict JSON 파싱 성공, incomplete 없음. store=false 적용.
  테스트 fixture 본문·후보·공개 이미지 2장을 사용했으며 실제 저장/큐/DB 처리 E2E는 미검증.

| 요청 | 모델 | 출력 한도 | 실제 출력 토큰(reasoning 포함) | 지연(초) |
| --- | --- | --- | --- | --- |
| 최종 제목 | Luna | 800 | 70 | 2.902 |
| 표지 제목 | Luna | 300 | 26 | 18.884 |
| 본문 장소 추론 | Terra | 8000 | 113 | 2.725 |
| 이미지 전사 기반 장소 단서 | Terra | 12000 | 164 | 3.419 |
| 장소 후보 선택 | Luna | 100 | 59 | 1.158 |
| 장소 태그 | Luna | 600 | 79 | 0.987 |
| 이미지 OCR | Terra | 4000 | 154 | 4.207 |

- 본문 장소명·지역, 전사문 주소·imageIndex=2, 후보 index=0, 본문 근거 QUIET/SOLO_DINING,
  표지·최종 제목 및 OCR의 원본 imageIndex=2/3을 확인했다.
- 한 번씩의 성공 사례이며 대량·긴 입력·다중 장소 및 기존 모델 대비 품질 동등성을 보장하지 않는다.
  가장 작은 후보 출력 한도 100은 이번 호출에서 59토큰 사용했다. 기존 한도와 timeout은 유지한다.
- 표지 요청은 18.884초로 가장 느렸다. 모든 호출은 기존 provider timeout 30초 이내였다.

## Dev 반영 결과 (2026-12-04 15:44 KST 확인)

- develop 병합 `c382ecc1`, 원격 포함 확인 및 병합 후 컨테이너 MySQL 제외 check 통과.
- [자동 이미지 빌드·Dev 배포](https://github.com/Nexters/nook-server/actions/runs/47282510412) 성공.
- API `nook-api:dev-517-c382ecc1`, worker `nook-worker:dev-517-c382ecc1`로 코드 버전 일치.
- `/opt/nook/api/.env`, `/opt/nook/dev-worker/.env`의 OPENAI_MODEL을 gpt-6-luna로 변경.
  새 이미지로 재생성 후 실제 컨테이너 환경변수 gpt-6-luna, 각각 healthy 및 health UP 확인.
  placeClueModel/imageTextModel override가 없어 코드의 gpt-6.1-terra 기본값 적용.
- worker 배포 스크립트는 IMAGE를 명령 환경으로 주입하며 `.env`의 IMAGE는 갱신하지 않는다.
  수동 재생성 시 반드시 현재 worker 이미지로 `IMAGE=<immutable-worker-image> docker compose ...`를 실행한다.
  이번 재생성에서 IMAGE 생략으로 과거 API 이미지가 잠시 올라갔으나 즉시 명시 태그로 교정했고,
  최종 worker 이미지·모델 설정·health를 다시 확인했다.
- main 대상 [PR #269](https://github.com/Nexters/nook-server/pull/269), 현재 이슈 커밋·파일만 포함.
- Live는 변경하지 않았다. 실제 게시물 저장/큐 처리 E2E와 기존 모델 대비 품질 비교는 남아 있다.

Linear: https://linear.app/nooknook/issue/NOOK-457
