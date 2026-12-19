# CI 테스트 시간 개선

CI `test` job이 평균적으로 약 10분 걸리는 문제를 측정으로 분석하고 개선하는 과정을 기록한다. 단계별로 근거(측정값)와 결정을 남기며, 개선을 적용할 때마다 이 문서에 추가한다.

## 현재 상태

| 단계 | 상태 |
|---|---|
| 1. 현황 측정(로그 분석) | 완료 |
| 2. 측정 도구를 CI에 추가 | 완료, CI 실행으로 확인(run 50484264934) |
| 3. 측정 결과 분석 | 완료. 캐시 크기 실험 필요(4절) |
| 4. 개선 적용 | 미착수 |

## 1. 현황

`test` job은 평균적으로 10분 걸린다. 이 Fork에서 확인할 수 있는 실행은 아래 3건이다.

| run | 이벤트 | `test` job 시간 |
|---|---|---:|
| 50478725902 | PR (`chore/ci-only`) | 8분 43초 |
| 50479845218 | push (`develop`) | 12분 56초 |
| 50484264934 | PR (`work/from-develop`) | 9분 31초 |

실행마다 8분 43초에서 12분 56초까지 차이가 난다. 단계별 시간은 가장 느렸던 run 50479845218이다.

| 단계 | 시간 |
|---|---:|
| Set up job | 3초 |
| checkout | 2초 |
| MySQL·Redis 기동 (`docker compose up --wait`) | 23초 |
| setup-gradle | 4초 |
| `./gradlew test` | 12분 12초 |
| Post setup-gradle (캐시 저장) | 8초 |

`./gradlew test`가 전체의 대부분이다. 같은 워크플로의 `migration-version`(3~6초)과 `lint`(11~13초)는 문제가 아니다.

run 50479845218에서 `./gradlew test` 안은 Gradle 시작부터 첫 테스트 결과 출력까지(컴파일 포함) 약 1분 43초, 첫 결과부터 마지막 결과까지(테스트 실행) 626초였다. 테스트는 4,177건(파라미터 케이스 포함), 클래스 약 600개이고 실패·건너뜀은 없었다.

## 2. 측정

두 가지 방법으로 측정했고 대상 run이 다르다.

| 방법 | 대상 run | 내용 |
|---|---|---|
| A. 로그 간격 | 50479845218 | `testLogging`이 출력하는 `클래스 > 테스트 PASSED` 줄 사이 간격을 뒤에 나온 줄의 클래스에 귀속한다. 도구를 넣기 전에 쓴 방법이며 추정값이다. |
| B. 결과 XML | 50484264934 | 3절의 측정 도구가 낸 요약이다. 클래스 시간(JUnit `testsuite` 시간)과 컨텍스트·컨테이너 로그를 쓴다. |

방법 B의 클래스 시간 합계는 480초다. 방법 A의 626초와 직접 비교할 수 없다(run과 방법이 다르다).

### 클래스별 시간

방법 B 기준 상위 10개 클래스는 모두 Testcontainers로 자체 컨테이너를 띄우는 클래스다. 상위 10개 합은 방법 A에서 293초(테스트 시간의 47%), 방법 B에서 177초(37%)다.

| 클래스 | 테스트 수 | A: 로그 간격(초) | B: 클래스(초) | B: 테스트 본문 합(초) |
|---|---:|---:|---:|---:|
| `RewardNotificationDatabaseProbeTest` | 15 | 101.0 | 54.5 | 47.2 |
| `QuizGenerationContentReviewMigrationTest` | 4 | 32.2 | 19.1 | 11.2 |
| `QuizGenerationContentReviewIntegrationTest` | 18 | 25.9 | 19.0 | - |
| `TicketRewardNotificationMigrationTest` | 14 | 29.6 | 16.6 | 5.7 |
| `RewardNotificationMetadataProbeTest` | 21 | 26.7 | 14.3 | 3.9 |
| `QuizCreatorRevisionMigrationTest` | 2 | 23.8 | 13.9 | 6.6 |
| `QuizCloseIntegrationTest` | 9 | 16.9 | 13.1 | - |
| `QuizCloseMigrationTest` | 1 | 14.6 | 10.3 | 2.9 |
| `QuizJudgeStaleLockTest` | 4 | 10.8 | 8.2 | - |
| `S3ObjectStorageTest` | 16 | 11.9 | 7.5 | - |

- 컨테이너를 쓰는 클래스는 `src/test`에 12개다. 상위 10개 중 9개가 `mysql:8.4.10`을, `S3ObjectStorageTest`가 S3Mock을 띄운다. `QuizGenerationContentReviewIntegrationTest`는 `redis:7.2.16-alpine`도 띄운다.
- 이 컨테이너는 `docker-compose.yml`로 CI에 이미 떠 있는 MySQL·Redis와 별개다.
- 클래스 시간에서 테스트 본문 합을 뺀 차이가 클래스 준비 시간(컨테이너 기동 등)이다. 마이그레이션 테스트는 이 차이가 7~11초이고, `RewardNotificationDatabaseProbeTest`는 7.3초다.
- `RewardNotificationDatabaseProbeTest`는 본문이 47.2초다. 가장 느린 테스트가 3.5초이고 15개가 고르게 느리다.
- 마이그레이션 테스트의 느린 테스트 하나가 2.7~3.7초다.

### Spring 컨텍스트 (방법 B)

| 항목 | 값 |
|---|---:|
| 컨텍스트 생성(캐시 미스) | 136회 |
| 캐시 적중 | 19,192회 |
| 컨텍스트 기동 합계(`Started … in N seconds`) | 167초 (클래스 시간 합 480초의 35%) |
| 캐시 크기 | 최대 16(`build.gradle`의 `spring.test.context.cache.maxSize`) |

- 캐시는 `./gradlew test` 시작 약 1분 40초 후(11:57:56)에 16개로 가득 찼고, 그 뒤에도 미스가 16에서 136까지 늘었다. 가득 찬 캐시에서 생기는 미스는 가장 오래된 컨텍스트를 밀어낸다. 그래서 최소 120개가 밀려났다.
- 밀려난 컨텍스트가 나중에 같은 설정으로 다시 요청되어 재생성됐는지는 이 로그로 알 수 없다. 미스 136회 중 몇 번이 재생성인지 확인하려면 캐시 크기를 키워 미스 횟수를 비교해야 한다(4절).
- 가장 느린 기동은 `CkingBackendApplicationTests`의 17.9초다(클래스 시간 18.6초, 본문 `contextLoads()` 0.4초). 그다음은 6.6초(`AbuseObservationEndToEndIntegrationTest`), 5.4초(`QuizGenerationContentReviewIntegrationTest`)다.
- `@SpringBootTest` 136개, `@WebMvcTest` 65개, `@DataJpaTest` 33개 클래스가 있고 `@MockitoBean` 126곳, `@Import` 37곳, `@TestPropertySource` 12곳이 쓰인다.

### Testcontainers 기동 (방법 B)

- 컨테이너 14개가 기동됐고 합계 79초다. 상위 10개는 모두 `mysql:8.4.10`이며 7.3~7.9초씩이다.
- 컨테이너 기동만 보면 클래스 시간 합 480초의 16%다. 앞 절의 큰 클래스 시간 대부분은 컨테이너 기동이 아니라 테스트 본문과 컨텍스트 기동이다.

### 직렬 실행

- `build.gradle`의 `test` task에 `maxParallelForks`가 없고 `junit-platform.properties`도 없다. Gradle 테스트 워커 하나가 순서대로 실행한다.
- 모든 통합 테스트가 같은 MySQL·Redis를 쓰고 31개 파일이 `deleteAll`·`TRUNCATE`·`flushAll` 계열로 데이터를 정리한다. 격리 없이 병렬 실행하면 서로 데이터를 지울 수 있다.
- `Thread.sleep`, Awaitility, `.await(`, `TimeUnit.*.sleep`이 `src/test`에 232곳 있다. 고정 대기의 비중은 확인하지 않았다.

## 3. 측정 도구

### 변경 파일

- `scripts/test-time-summary.py`: `build/test-results/test/*.xml`을 읽어 Markdown 요약을 출력한다.
- `.github/workflows/cicd.yml` `test` job:
  - `./gradlew test`에 `LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_TEST_CONTEXT_CACHE=DEBUG`를 준다. Spring이 컨텍스트 캐시 적중·미스 통계를 로그로 남기고, 로그는 결과 XML의 `system-out`에 들어간다. 저장소의 테스트 설정 파일은 바꾸지 않았다.
  - `테스트 시간 요약` 단계가 요약을 `$GITHUB_STEP_SUMMARY`에 쓴다.
  - `테스트 결과 XML 업로드` 단계가 결과 XML을 `test-results` 아티팩트로 7일간 보관한다.
  - 두 단계는 테스트가 실제로 끝난 경우에만 실행한다(`!cancelled()`이고 test 단계가 success 또는 failure). 실행이 취소되면 불완전한 결과를 읽지 않기 위해서다.

### 요약에 나오는 항목

| 항목 | 의미 |
|---|---|
| 느린 클래스 상위 25개 | 클래스별 시간, 누적 비율, 테스트 수 |
| 컨텍스트 캐시 | 적중·미스(=컨텍스트 생성)·실패 횟수. 미스가 최대 크기(16)보다 크면 밀려난 컨텍스트를 다시 만들었을 수 있다는 안내 |
| `Started … in N seconds` | 컨텍스트 기동 횟수와 합계, 가장 느린 10건 |
| Testcontainers 기동 | `Container … started in PT…S` 로그로 집계한 이미지별 기동 시간 상위 10건 |

### 로컬 실행

```bash
LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_TEST_CONTEXT_CACHE=DEBUG ./gradlew test
python3 scripts/test-time-summary.py build/test-results/test 25
```

CI 아티팩트를 받아서 같은 요약을 다시 만들 수 있다.

```bash
gh run download <run id> -n test-results -D <빈 디렉터리>
python3 scripts/test-time-summary.py <빈 디렉터리> 25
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

- PR의 CI(run 50484264934)에서 요약 단계와 업로드 단계가 모두 success였다. 아티팩트의 결과 XML 599개로 2절의 방법 B 수치를 냈다. 캐시 통계, `Started` 로그, 컨테이너 기동 로그가 모두 남았다.

## 4. 개선 후보

적용 전이다. 절감 시간은 추정하지 않고 측정된 상한만 적는다.

| 후보 | 근거 | 위험·선행 작업 |
|---|---|---|
| 컨텍스트 캐시 크기 실험 | 미스 136회, 기동 합 167초(35%). 캐시 최대 16에서 최소 120개가 밀려남 | 캐시 크기를 키워 CI를 돌리고 미스가 136보다 줄면 재생성이 있다는 뜻이다. 늘리면 힙(1g)이 부족해질 수 있다(`build.gradle`에 OOM 이력 주석) |
| 컨텍스트 조합 정리(`@MockitoBean`·`@Import`·`@TestPropertySource` 통일) | 컨텍스트 136개를 클래스 약 234개(`@SpringBootTest`·`@WebMvcTest`·`@DataJpaTest`)가 쓴다 | 위 실험으로 재생성 여부를 먼저 확인 |
| Probe 테스트 2개를 기본 `test`에서 분리(태그 + 별도 task) | 두 클래스 시간 합이 방법 B에서 68.8초, 방법 A에서 127.7초. `load`, `drawing-memory` 태그를 같은 방식으로 이미 분리해 쓴다 | 회귀 검증 주기 결정 필요 |
| 마이그레이션 테스트를 마이그레이션이 바뀐 PR에서만 실행 | `migration-compat` job이 같은 방식을 쓴다. 마이그레이션 테스트 4개(`*MigrationTest`)의 방법 B 시간 합 59.9초 | develop push에서는 전체 실행해 안전망 유지 |
| 컨테이너를 JVM당 하나로 공유 | 컨테이너 기동 합계가 79초다. 절감 상한이 이 값이고, 클래스의 테스트 본문 시간은 줄지 않는다 | 클래스별 MySQL 옵션 동일 여부, 스키마 격리 확인 |
| 단위 테스트와 통합 테스트 job 분리 | 통합 테스트만 DB·Redis가 필요하다 | job 수 증가 |
| Gradle `maxParallelForks` | 현재 단일 워커 | 공유 DB·Redis 격리가 선행되어야 한다 |
| 고정 `sleep`을 Awaitility로 교체 | 232곳 중 고정 대기 비중 미확인 | 측정 전 |

우선순위: 컨텍스트 캐시 크기 실험을 먼저 한다. 컨텍스트 기동이 가장 큰 단일 항목이고(167초), 재생성 여부에 따라 이후 판단이 달라진다.

## 변경 이력

| 날짜 | 내용 |
|---|---|
| 2026-12-19 | 현황 측정(run 50479845218 분석), 측정 도구 추가 |
| 2026-12-19 | 측정 도구의 첫 CI 결과(run 50484264934) 반영: 컨테이너 기동이 병목이라는 가설 수정, 컨텍스트 캐시 미스 136회 확인 |
