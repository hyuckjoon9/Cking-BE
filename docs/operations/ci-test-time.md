# CI 테스트 시간 개선

CI `test` job이 약 13분 걸리는 문제를 측정으로 분석하고 개선하는 과정을 기록한다. 단계별로 근거(측정값)와 결정을 남기며, 개선을 적용할 때마다 이 문서에 추가한다.

## 현재 상태

| 단계 | 상태 |
|---|---|
| 1. 현황 측정(로그 분석) | 완료 |
| 2. 측정 도구를 CI에 추가 | 완료, 첫 CI 실행 결과 미확인 |
| 3. 개선 적용 | 미착수 |

## 1. 현황

대상 실행은 develop push의 CI(run `50479845218`)다. `test` job 전체가 12분 56초였고 단계별 시간은 아래와 같다.

| 단계 | 시간 |
|---|---:|
| Set up job | 3초 |
| checkout | 2초 |
| MySQL·Redis 기동 (`docker compose up --wait`) | 23초 |
| setup-gradle | 4초 |
| `./gradlew test` | 12분 12초 |
| Post setup-gradle (캐시 저장) | 8초 |

`./gradlew test`가 전체의 대부분을 차지한다. 같은 워크플로의 `migration-version`(6초)과 `lint`(11초)는 문제가 아니다.

### `./gradlew test` 내부

Actions 로그의 타임스탬프로 나눈 결과다.

| 구간 | 시간 |
|---|---:|
| Gradle 시작 ~ 첫 테스트 결과 출력 (컴파일 포함) | 약 1분 43초 (11:07:46 → 11:09:29) |
| 테스트 실행 (첫 결과 ~ 마지막 결과) | 626초 (10분 26초) |

테스트는 4,177건(파라미터 케이스 포함), 클래스 597개이고 실패·건너뜀은 없었다.

## 2. 원인 분석

### 측정 방법

`testLogging`이 `passed` 이벤트를 출력하므로 로그의 `클래스 > 테스트 PASSED` 줄 사이 간격을 구했다. 간격은 뒤에 나온 줄의 클래스에 귀속한다. 그래서 클래스의 컨텍스트·컨테이너 기동 시간이 그 클래스에 포함된다. 로그 줄 간격으로 추정한 값이라 오차가 있고, 실행 1회분이다.

### 결과 1: 전용 컨테이너를 쓰는 클래스 10개가 전체 테스트 시간의 47%

테스트 시간 626초 중 10초 이상 걸린 클래스는 10개이고 합이 293초(47%)다. 10개 모두 Testcontainers로 자체 컨테이너를 띄우는 클래스다.

| 시간(초) | 테스트 수 | 클래스 |
|---:|---:|---|
| 101.0 | 15 | `RewardNotificationDatabaseProbeTest` |
| 32.2 | 4 | `QuizGenerationContentReviewMigrationTest` |
| 29.6 | 14 | `TicketRewardNotificationMigrationTest` |
| 26.7 | 21 | `RewardNotificationMetadataProbeTest` |
| 25.9 | 18 | `QuizGenerationContentReviewIntegrationTest` |
| 23.8 | 2 | `QuizCreatorRevisionMigrationTest` |
| 16.9 | 9 | `QuizCloseIntegrationTest` |
| 14.6 | 1 | `QuizCloseMigrationTest` |
| 11.9 | 16 | `S3ObjectStorageTest` |
| 10.8 | 4 | `QuizJudgeStaleLockTest` |

- `src/test`에서 Testcontainers를 쓰는 클래스는 12개다(`@Container`, `GenericContainer` 등으로 검색).
- 상위 10개 중 9개는 클래스마다 `mysql:8.4.10` 컨테이너를 띄운다(`QuizGenerationContentReviewIntegrationTest`는 `redis:7.2.16-alpine`도 띄운다). `S3ObjectStorageTest`는 S3Mock 컨테이너를 쓴다.
- 이 컨테이너들은 `docker-compose.yml`로 CI에 이미 떠 있는 MySQL·Redis와 별개다.
- 마이그레이션·Probe 테스트는 컨테이너에 Flyway 마이그레이션을 적용한다(Probe는 `target("88")`까지).

### 결과 2: 나머지 약 333초는 Spring 컨텍스트와 대기 시간으로 추정하지만 아직 측정하지 못했다

- 상위 10개를 뺀 587개 클래스가 333초를 쓴다. 클래스당 평균 0.6초이고 대부분 5초 미만이다.
- `@SpringBootTest` 136개, `@WebMvcTest` 65개, `@DataJpaTest` 33개 클래스가 있다.
- `@MockitoBean`이 126곳, `@Import`가 37곳, `@TestPropertySource`가 12곳이다. 조합마다 컨텍스트 캐시 키가 달라진다.
- `build.gradle`에서 `spring.test.context.cache.maxSize`를 16으로 제한해 두었다(OOM 방지, 힙 1g). 컨텍스트 종류가 16개보다 많으면 캐시에서 밀려난 컨텍스트를 다시 만든다.
- 컨텍스트가 실제로 몇 번 만들어지는지는 현재 로그에 없어 알 수 없다(2단계에서 측정 추가).
- `Thread.sleep`, Awaitility, `.await(`, `TimeUnit.*.sleep`이 `src/test`에 232곳 있다. 고정 대기가 얼마나 되는지는 확인하지 않았다.

### 결과 3: 테스트가 단일 워커로 직렬 실행된다

- `build.gradle`의 `test` task에 `maxParallelForks`가 없고 `junit-platform.properties`도 없다. Gradle 테스트 워커 하나가 순서대로 실행한다.
- 모든 통합 테스트가 같은 MySQL·Redis를 쓰고, 31개 파일이 `deleteAll`·`TRUNCATE`·`flushAll` 계열로 데이터를 정리한다. 병렬 실행하면 서로 데이터를 지울 수 있어 격리 없이는 병렬화할 수 없다.

## 3. 측정 도구 추가

원인 분석의 빈 부분(컨텍스트 생성 횟수, 컨테이너 기동 시간, 느린 클래스)을 CI 실행마다 확인하려고 추가했다.

### 변경 파일

- `scripts/test-time-summary.py`: `build/test-results/test/*.xml`을 읽어 Markdown 요약을 출력한다.
- `.github/workflows/cicd.yml` `test` job:
  - `./gradlew test`에 `LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_TEST_CONTEXT_CACHE=DEBUG`를 준다. Spring이 컨텍스트 캐시 적중·미스 통계를 로그로 남긴다. 로그는 결과 XML의 `system-out`에 들어간다. 저장소의 테스트 설정 파일은 바꾸지 않았다.
  - `테스트 시간 요약` 단계가 요약을 `$GITHUB_STEP_SUMMARY`에 쓴다.
  - `테스트 결과 XML 업로드` 단계가 결과 XML을 `test-results` 아티팩트로 7일간 보관한다.
  - 두 단계는 테스트가 실제로 끝난 경우에만 실행한다(`!cancelled()`이고 test 단계가 success 또는 failure). PR에 새 커밋이 올라와 실행이 취소되면 불완전한 결과를 읽지 않기 위해서다.

### 요약에 나오는 항목

| 항목 | 의미 |
|---|---|
| 느린 클래스 상위 25개 | 클래스별 시간, 누적 비율, 테스트 수 |
| 컨텍스트 캐시 | 적중·미스(=컨텍스트 생성)·실패 횟수. 미스가 최대 크기(16)보다 크면 밀려난 컨텍스트를 다시 만들었을 수 있다는 안내 |
| `Started … in N seconds` | 컨텍스트 기동 횟수와 합계, 가장 느린 10건 |
| Testcontainers 기동 | 컨테이너 기동 로그(`Container … started in PT…S`)가 있을 때 이미지별 기동 시간 상위 10건 |

### 로컬에서 실행하기

```bash
LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_TEST_CONTEXT_CACHE=DEBUG ./gradlew test
python3 scripts/test-time-summary.py build/test-results/test 25
```

### 검증

- 컨트롤러 테스트 2개를 로컬에서 실행해 캐시 통계와 `Started … in N seconds` 로그가 결과 XML에 들어가는 것을 확인했다.
- 코드 리뷰에서 지적된 아래 오류를 수정했고, 합성 XML로 확인했다.

| 오류 | 수정 |
|---|---|
| 캐시 통계를 `missCount`만 비교해 고르면 파일 순회 순서에 따라 적중 횟수가 작게 나옴 | 적중+미스+실패 합이 가장 큰 스냅샷을 선택 |
| 컨테이너 기동 시간이 60초 이상이면(`PT1M5.5S`) 파싱되지 않음 | 시·분·초를 모두 파싱 |
| 테스트가 시작되기 전에 취소·실패해도 요약 단계가 실행됨 | test 단계의 결과로 실행 조건을 제한 |
| 총 시간이 0초이면 나눗셈 예외 | 0이면 비율을 0으로 출력 |

### 아직 확인하지 못한 것

- 전체 CI에서 실행한 결과. 첫 실행에서 컨텍스트 미스 횟수와 컨테이너 기동 로그가 남는지 확인해야 한다. 컨테이너 로그가 남지 않으면 해당 표만 비고 나머지 요약은 정상 출력된다.
- 컨텍스트 캐시 크기 16이 시간에 영향을 주는지. 미스 횟수가 확인된 뒤 판단한다.

## 4. 개선 후보

적용 전이며, 측정 결과로 우선순위를 확정한다. 절감 시간은 추정하지 않고 현재 확인된 측정값만 적는다.

| 후보 | 근거 | 위험 |
|---|---|---|
| Probe 테스트 2개를 기본 `test`에서 분리 (태그 + 별도 task) | 두 클래스의 측정 시간 합이 127.7초(101.0 + 26.7). 분리하면 그만큼이 기본 실행에서 빠진다. 이미 `load`, `drawing-memory` 태그를 같은 방식으로 분리해 쓰고 있다 | 회귀 검증 주기 결정 필요 |
| 컨테이너를 클래스마다 띄우지 않고 JVM당 하나로 공유 | 마이그레이션·Probe·통합 클래스가 각자 `mysql:8.4.10`을 띄운다 | 클래스마다 MySQL 옵션이 같은지, 스키마 격리가 되는지 확인 필요 |
| 마이그레이션 테스트를 마이그레이션이 바뀐 PR에서만 실행 | `migration-compat` job이 이미 같은 방식(마이그레이션 변경 여부로 실행 결정)을 쓴다 | develop push에서는 전체 실행해 안전망 유지 필요 |
| 단위 테스트와 통합 테스트 job 분리 | 통합 테스트만 DB·Redis가 필요하다. job을 나눠 병렬 실행하면 같은 DB를 공유하지 않아 격리 문제가 없다 | job 수 증가 |
| Gradle `maxParallelForks` | 현재 단일 워커 | 공유 DB·Redis 격리가 선행되어야 한다 |
| 컨텍스트 캐시·`@MockitoBean` 조합 정리 | 컨텍스트 미스 횟수 측정 후 판단 | 측정 전 |
| 고정 `sleep`을 Awaitility로 교체 | 232곳 중 고정 대기 비중 미확인 | 측정 전 |

## 변경 이력

| 날짜 | 내용 |
|---|---|
| 2026-12-19 | 현황 측정(run 50479845218 분석), 측정 도구 추가 |
