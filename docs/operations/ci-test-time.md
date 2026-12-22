# CI 테스트 시간 개선

CI `test` job이 평균적으로 약 10분 걸리는 문제를 측정으로 분석하고 개선하는 과정을 기록한다. 단계별로 근거(측정값)와 결정을 남기며, 개선을 적용할 때마다 이 문서에 추가한다.

## 현재 상태

| 단계 | 상태 |
|---|---|
| 1. 현황 측정(로그 분석) | 완료 |
| 2. 측정 도구를 CI에 추가 | 완료, CI 실행으로 확인(run 50484264934) |
| 3. 측정 결과 분석 | 완료 |
| 4. 컨텍스트 캐시 크기 실험 | 완료. 확대 기각(5절) |
| 5. 개선 적용 | 진행 중. 마이그레이션 테스트 조건부 실행 적용(6절), 효과는 CI로 측정함. 3개 클래스 제외는 확인했으나 시간 단축은 러너 편차에 묻혀 확정되지 않음(6절) |

## 1. 현황

`test` job은 평균적으로 10분 걸린다. 이 Fork에서 확인할 수 있는 실행은 아래 5건이다.

| run | 이벤트 | `test` job 시간 |
|---|---|---:|
| 50478725902 | PR (`chore/ci-only`) | 8분 43초 |
| 50479845218 | push (`develop`) | 12분 56초 |
| 50484264934 | PR (`work/from-develop`) | 9분 31초 |
| 50872087928 | PR (`exp/context-cache-size`) | 10분 28초 |
| 50876906047 | PR (`exp/context-cache-size`) | 11분 28초 |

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
- 밀려난 컨텍스트가 나중에 같은 설정으로 다시 요청되어 재생성됐는지는 이 로그로 알 수 없었다. 캐시 크기를 키운 실험(5절)에서 미스 136회 중 재생성은 6회로 확인했다.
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

적용 전이다. 절감 시간은 측정값과 추정(근사치)을 구분해 적는다.

| 후보 | 근거 | 위험·선행 작업 |
|---|---|---|
| 컨텍스트 캐시 크기 확대 | **기각(5절).** 재생성은 6회뿐이다. 평균 기동 기준 약 8~10초(근사치)이고, 실측 기동 합계도 줄지 않았다(187초 → 209초) | 256개 캐시는 힙 2g에서 OOM이 났고(4g에서 완주) MySQL 동시 연결이 190개까지 늘어 기본 상한(151)을 넘는다 |
| 컨텍스트 설정 종류 줄이기(`@MockitoBean`·`@Import`·`@TestPropertySource` 통일) | 서로 다른 컨텍스트 설정이 130개다(5절). 컨텍스트 기동 합이 run 50484264934에서 167초(35%), run 50876906047에서 187~209초(31~37%)다 | 130개가 어떤 설정 차이로 갈라지는지 분석이 먼저다 |
| Probe 테스트 2개를 기본 `test`에서 분리(태그 + 별도 task) | 두 클래스 시간 합이 방법 B에서 68.8초, 방법 A에서 127.7초. `load`, `drawing-memory` 태그를 같은 방식으로 이미 분리해 쓴다 | 회귀 검증 주기 결정 필요 |
| 마이그레이션 테스트를 마이그레이션이 바뀐 PR에서만 실행. **적용(6절)** | `migration-compat` job이 같은 방식을 쓴다. 대상 3개 클래스의 클래스 시간 합이 43.3~63.8초 | develop·main push에서는 전체 실행해 안전망 유지. 앱 코드에 의존하는 `TicketRewardNotificationMigrationTest`는 제외 |
| 컨테이너를 JVM당 하나로 공유 | 컨테이너 기동 합계가 79초다. 절감 상한이 이 값이고, 클래스의 테스트 본문 시간은 줄지 않는다 | 클래스별 MySQL 옵션 동일 여부, 스키마 격리 확인 |
| 단위 테스트와 통합 테스트 job 분리 | 통합 테스트만 DB·Redis가 필요하다 | job 수 증가 |
| Gradle `maxParallelForks` | 현재 단일 워커 | 공유 DB·Redis 격리가 선행되어야 한다 |
| 고정 `sleep`을 Awaitility로 교체 | 232곳 중 고정 대기 비중 미확인 | 측정 전 |

우선순위: 효과 대비 위험이 낮은 항목(마이그레이션 테스트 조건부 실행, Probe 테스트 분리)부터 적용한다. 컨텍스트 기동이 가장 큰 단일 항목이지만 캐시 크기로는 줄일 수 없다는 것이 5절에서 확인됐다.

## 5. 실험: 컨텍스트 캐시 크기

캐시 최대 16에서 컨텍스트 생성이 136회였고 최소 120개가 밀려났다. 밀려난 컨텍스트가 다시 만들어진 것인지 확인하고, 캐시 확대가 시간을 줄이는지 보려고 캐시 크기와 테스트 힙을 바꿔 CI를 돌렸다.

### 방법

- `build.gradle`의 캐시 크기와 테스트 힙을 `-PtestContextCacheSize`, `-PtestMaxHeap`으로 바꿀 수 있게 했다(기본값 16, 1g).
- 기존 `test` job과 같은 단계의 실험 job `test-cache-experiment`를 조합별로 병렬 실행했다.
- 컨텍스트마다 Hikari 연결 3개를 유지해 캐시를 키우면 MySQL 기본 `max_connections`(151)를 넘을 수 있어서, 모든 조합에서 1000으로 올리고 `Max_used_connections`를 기록했다.
- 실험 코드는 머지하지 않고 PR #4를 닫았다. 브랜치 `exp/context-cache-size`에 남아 있다.

### 1차 실행 (run 50872087928): 4개 조합 모두 실패

| 조합 | 결과 | 진행 | 미스 | 캐시 사용 |
|---|---|---|---|---|
| 16/1g | MySQL 설정 단계 실패 | 0건 | - | - |
| 64/1g | `OutOfMemoryError: Java heap space` | 2781/4177건 | 100 | 63/64 |
| 256/1g | MySQL 설정 단계 실패 | 0건 | - | - |
| 256/2g | `OutOfMemoryError: Java heap space` | 3827/4177건 | 120 | 119/256 |

- **MySQL 설정 단계**: `docker compose up --wait`가 끝난 직후 `mysql`로 접속하면 소켓이 아직 열리지 않아 `ERROR 2002`가 났다. 접속을 최대 30회 재시도하도록 고쳤다.
- **OOM**: 캐시를 키우면 컨텍스트를 더 오래 들고 있어 힙이 모자랐다. `build.gradle`의 캐시 16·힙 1g 설정이 OOM 이력 때문이라는 것이 확인됐다. 64/1g는 컨텍스트 로드 실패가 연쇄해 테스트 22건이 실패했다.
- 256/2g는 캐시가 가득 차지 않은 채(119/256) 중단됐다. 그 시점까지의 미스 120회는 서로 다른 설정의 첫 생성이다. 기준선의 전체 미스가 136회이므로 재생성은 최대 16회라는 상한을 얻었다.

### 2차 실행 (run 50876906047): 조합을 16/1g와 256/4g로 줄여 완주

| 항목 | 16/1g (대조) | 256/4g |
|---|---|---|
| 결과 | 성공 | 성공 |
| 테스트 | 4177건 | 4177건 |
| 컨텍스트 생성(캐시 미스) | 136 | 130 |
| 캐시 적중 | 19,192 | 19,204 |
| 캐시 사용 | 16/16 | 130/256 |
| 컨텍스트 기동 합계 | 187초 | 209초 |
| 클래스 시간 합계 | 610초 | 560초 |
| 실험 job 시간 | 11분 49초 | 10분 56초 |
| MySQL 최대 동시 연결 | 46 | 190 |

같은 실행의 기본 `test` job(캐시 16, 연결 상한 기본값)은 11분 28초였다.

### 해석

- **서로 다른 컨텍스트 설정은 130개다.** 256에서는 캐시가 가득 차지 않아(130/256) 미스 130회가 모두 첫 생성이다.
- **기준선(캐시 16)의 재생성은 6회다**(136 − 130). 컨텍스트 하나의 평균 기동이 1.4~1.6초(187초 ÷ 136, 209초 ÷ 130)이므로 재생성 비용은 평균 기동 기준 약 8~10초(근사치)다. 재생성된 6개가 어떤 컨텍스트인지는 특정하지 않아 상한은 아니다.
  - 이 값은 두 조합의 테스트 순서와 컨텍스트 구성이 같다는 가정 위의 근사치다. 기준선의 적중·미스는 3회 실행 모두 19,192 / 136으로 같았다. 다만 적중+미스 합이 19,328(16)과 19,334(256)로 6 차이 나는 이유는 확인하지 않았다.
- **시간은 줄었다고 볼 수 없다.** 53초 차이는 이 Fork의 실행 편차(8분 43초~12분 56초) 안이다. 컨텍스트 기동 합계는 256 쪽이 더 컸다(209초 대 187초).
- **비용이 따른다.** 256개 캐시는 힙 2g에서 OOM이 났고 4g에서 완주했다(필요한 힙은 2g 초과 4g 이하이며 정확한 값은 측정하지 않았다). MySQL 최대 동시 연결이 46에서 190으로 늘어 기본 상한 151을 넘었다. 상한을 올리지 않았다면 연결 오류로 실패했을 것이다.

### 결정

- 캐시 크기 확대는 하지 않는다. 기본 설정(캐시 16, 힙 1g)을 유지한다.
- 컨텍스트 기동 합 167~209초는 서로 다른 설정 130개를 각각 한 번씩 만드는 비용이다. 줄이려면 설정 종류를 줄여야 한다. 다음 작업은 130개가 어떤 설정 차이로 갈라지는지 분석하는 것이다.

## 6. 개선 적용: 마이그레이션 테스트 조건부 실행

### 대상

`@Tag("migration")`을 붙인 3개 클래스다. 모두 전용 `mysql:8.4.10` 컨테이너에 Flyway로 특정 버전까지 마이그레이션을 적용해 검증하며, 앱 코드(`kr.co.cking` import)와 Spring을 쓰지 않아 마이그레이션 SQL에만 의존한다.

| 클래스 | 테스트 | 클래스 시간 (run 50484264934) | 클래스 시간 (run 50876906047) |
|---|---:|---:|---:|
| `QuizGenerationContentReviewMigrationTest` | 4 | 19.1초 | 30.7초 |
| `QuizCreatorRevisionMigrationTest` | 2 | 13.9초 | 19.3초 |
| `QuizCloseMigrationTest` | 1 | 10.3초 | 13.8초 |
| 합 | 7 | 43.3초 | 63.8초 |

`TicketRewardNotificationMigrationTest`는 태그를 붙이지 않았다. 앱 코드 import 4개와 Spring을 사용하고 현재 Entity 기준으로 JPA 검증을 하므로, 마이그레이션이 바뀌지 않아도 앱 코드 변경으로 깨질 수 있다. 이 클래스는 항상 실행한다.

### 변경

- `build.gradle`: `-PskipMigrationTests`(값 없음 또는 `true`)일 때만 `test` task가 `migration` 태그를 제외한다. 속성이 없거나 `false`면(로컬, push) 모두 실행한다.
- `.github/workflows/cicd.yml`: `test` job의 checkout을 `fetch-depth: 2`로 바꾸고, `마이그레이션 테스트 범위 결정` 단계가 PR 병합 커밋의 첫 번째 부모(대상 브랜치)와 비교한다. 아래 경로가 모두 바뀌지 않은 PR에서만 `-PskipMigrationTests`를 붙인다.

| 경로 | 이유 |
|---|---|
| `src/main/resources/db/migration` | 검증 대상 |
| `src/test/java/**/*MigrationTest.java` | 테스트 자체의 변경. `migration` 태그는 이 파일명 규칙을 따르는 클래스에만 붙인다 |
| `build.gradle` | Flyway 등 의존성 변경 |
| `.github/workflows/cicd.yml` | 이 규칙 자체의 변경 |

- `develop`·`main` push는 항상 전체를 실행한다.

### 검증

- 로컬: `-PskipMigrationTests`가 있을 때 3개 클래스가 `No tests found`로 제외되고, 없으면 발견되며, 태그가 없는 `TicketRewardNotificationMigrationTest`는 항상 발견되는 것을 확인했다. 일반 테스트는 영향이 없다(로컬에 Docker가 없어 컨테이너 테스트는 SKIPPED·`initializationError`).
- 경로 판정: 스크래치 저장소에서 병합 커밋을 만들어 `fetch-depth: 2` 얕은 복제로 확인했다. 문서만 변경 → 건너뜀, 앱 코드 변경 → 건너뜀, 마이그레이션 SQL·`*MigrationTest`·`build.gradle`·워크플로 변경 → 실행, push 이벤트 → 실행.

### 트레이드오프

- 마이그레이션과 무관한 PR은 이 3개 클래스를 건너뛰므로 PR 검증에서 빠진다. 문제는 develop push에서 발견된다.
- 이 규칙은 위 경로 목록에 의존한다. 마이그레이션 테스트가 새 경로에 의존하게 되면 목록을 갱신해야 한다.
- 적용 전 예상은 43.3~63.8초였고, 건너뛴 실행의 CI 측정 결과는 아래 표와 같다.

### 적용 후 CI 결과

| 실행 | 변경 경로 | 판정 | `test` job |
|---|---|---|---:|
| PR #6 (run 50939448122) | `cicd.yml`, `build.gradle`, `*MigrationTest.java` | 건너뜀: false (전체 실행) | 10분 37초 |
| develop push (run 50942384108) | PR #6 머지 | 건너뜀: false (push는 항상 전체 실행) | 10분 52초 |
| PR #7 (run 50942482779) | `docs/`만 | 건너뜀: true | 9분 58초 |
| PR #7 재실행 (run 50945329224) | `docs/`만 | 건너뜀: true | 11분 19초 |

`lint`(actionlint 포함)·`migration-version`·`migration-compat`은 통과했다.

### 건너뜀 효과 측정

| 실행 | `gradlew test` 단계 | 클래스 시간 합 | 클래스 / 테스트 |
|---|---:|---:|---|
| PR #6 (전체) | 9분 59초 | 548초 | 598 / 4177 |
| develop push (전체) | 10분 24초 | 563초 | 598 / 4177 |
| PR #7 (건너뜀) | 9분 18초 | 504초 | 595 / 4170 |
| PR #7 재실행 (건너뜀) | 10분 38초 | 577초 | 595 / 4170 |

- PR #7의 결과 XML에 `Quiz*MigrationTest` 3개 클래스가 없고, `TicketRewardNotificationMigrationTest`는 14건 실행됐다.
- 두 건너뜀 실행 모두 `Quiz*MigrationTest` 3개 클래스가 결과 XML에 없다(595 / 4170).
- 같은 설정의 건너뜀 실행끼리 단계가 80초(9분 18초 / 10분 38초), 클래스 시간 합이 73초(504초 / 577초) 차이 난다. 재실행은 컨텍스트 기동 로그 합이 251초로 첫 실행(212초)보다 39초 길었다. 전체 실행끼리의 차이(25초)와 합쳐 러너 편차가 효과(약 50초)와 비슷하거나 크다.
- 전체 실행 2회 평균 대비 건너뜀 2회 평균의 차이는 단계 약 13.5초(2.2%), 클래스 시간 합 약 15초(2.7%), `test` job 약 6초(0.9%)다. 단일 실행의 비교(첫 PR #7 실행은 단계 53.5초 단축)는 효과를 과대하게 보여 준다.
- 결론: 3개 클래스가 빠지는 것(약 44~52초 분량)은 확인했으나, `test` job 시간 단축은 이 표본 수로는 러너 편차 안에서 확정되지 않는다. 확정하려면 같은 조건의 실행을 더 모아야 한다.

## 변경 이력

| 날짜 | 내용 |
|---|---|
| 2026-12-19 | 현황 측정(run 50479845218 분석), 측정 도구 추가 |
| 2026-12-19 | 측정 도구의 첫 CI 결과(run 50484264934) 반영: 컨테이너 기동이 병목이라는 가설 수정, 컨텍스트 캐시 미스 136회 확인 |
| 2026-12-22 | 컨텍스트 캐시 크기 실험 결과 반영(run 50872087928, 50876906047): 서로 다른 컨텍스트 130개, 재생성 6회, 캐시 확대 기각 |
| 2026-12-22 | 마이그레이션 테스트 조건부 실행 적용 |
| 2026-12-22 | 조건부 실행 효과 측정: 건너뜀 2회 평균이 전체 2회 평균보다 단계 약 13.5초 짧으나 러너 편차(건너뜀끼리 80초 차이)에 묻혀 단축은 확정되지 않음 |
