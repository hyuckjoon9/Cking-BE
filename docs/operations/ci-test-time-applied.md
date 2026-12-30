# CI 테스트 시간 개선: 적용 기록

[CI 테스트 시간 개선](ci-test-time.md)의 4절 개선 후보 중 적용한 항목의 변경, 검증, 트레이드오프, 측정 결과를 기록한다. 항목을 적용할 때마다 절을 추가한다.

## 1. 마이그레이션 테스트 조건부 실행

### 대상

`@Tag("migration")`을 붙인 3개 클래스다. 모두 `mysql:8.4.10` 컨테이너에 Flyway로 특정 버전까지 마이그레이션을 적용해 검증하며, 앱 코드(`kr.co.cking` 운영 코드)와 Spring을 쓰지 않아 마이그레이션 SQL에만 의존한다. 컨테이너는 3절의 테스트 헬퍼 `SharedMySql`에서 받는다.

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
| `src/test/java/kr/co/cking/support/SharedMySql.java` | 3개 클래스가 컨테이너를 받는 공용 헬퍼(MySQL 이미지·옵션·비밀번호·데이터베이스 생성). 헬퍼만 바뀐 PR에서 건너뛰지 않기 위함 |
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
| develop push (run 50942384108) | PR #6 머지 | 건너뜀: false (push는 항상 전체 실행) | 11분 8초 |
| PR #7 (run 50942482779) | `docs/`만 | 건너뜀: true | 9분 58초 |
| PR #7 재실행 (run 50945329224) | `docs/`만 | 건너뜀: true | 11분 19초 |
| PR #7 3회차 (run 50949552401) | `docs/`만 | 건너뜀: true | 7분 38초 |

`lint`(actionlint 포함)·`migration-version`·`migration-compat`은 통과했다.

### 건너뜀 효과 측정

| 실행 | `gradlew test` 단계 | 클래스 시간 합 | 클래스 / 테스트 |
|---|---:|---:|---|
| PR #6 (전체) | 9분 59초 | 548초 | 598 / 4177 |
| develop push (전체) | 10분 24초 | 563초 | 598 / 4177 |
| PR #7 (건너뜀) | 9분 18초 | 504초 | 595 / 4170 |
| PR #7 재실행 (건너뜀) | 10분 38초 | 577초 | 595 / 4170 |
| PR #7 3회차 (건너뜀) | 6분 55초 | 374초 | 595 / 4170 |

- 건너뜀 3회(PR #7, 재실행, 3회차) 모두 결과 XML에 `Quiz*MigrationTest` 3개 클래스가 없고(595 / 4170), `TicketRewardNotificationMigrationTest`는 14건 모두 실행·통과했다. 전체 실행 2회에는 3개 클래스 7건이 있었다.
- 전체 실행에서 측정한 3개 클래스의 클래스 시간 합은 PR #6이 51.9초, develop push가 43.3초다(적용 전 측정 43.3~63.8초 범위 안).
- 같은 설정의 건너뜀 3회끼리 단계가 최대 223초(6분 55초 ~ 10분 38초), 클래스 시간 합이 최대 203초(374초 ~ 577초) 차이 난다. 컨텍스트 기동 로그 합도 150~251초로 달랐다(1회차 212초, 재실행 251초, 3회차 150초). 코드·구성이 같은 실행 사이의 차이이므로 러너 성능 편차이며, 이 편차가 효과(약 43~52초)의 4배 이상이다.
- 전체 2회 평균 대비 건너뜀 3회 평균의 차이는 단계 74.5초(건너뜀 평균 537초 / 전체 평균 611.5초), 클래스 시간 합 70.5초(485초 / 555.5초), `test` job 74.2초(578.3초 / 652.5초)다. 이 차이는 3회차 한 번이 크게 빨랐던 영향이 크고, 건너뜀 효과(43~52초)보다 크므로 효과만으로 설명되지 않는다. 건너뜀 실행 하나를 전체 2회 평균(단계 611.5초)과 비교해도 결과가 갈린다(1회차 558초는 53.5초 짧고, 재실행 638초는 26.5초 길고, 3회차 415초는 196.5초 짧다). 효과를 확정하지 못한다.
- 결론: 3개 클래스가 빠지는 것(전체 실행 2회 실측 43.3~51.9초 분량)은 확인했으나, `test` job 시간 단축은 이 표본 수로는 러너 편차 안에서 확정되지 않는다. 1~2분 단위의 효과는 같은 조건의 실행을 여러 번 모은 평균으로만 비교할 수 있다.

## 2. Probe 테스트 경로 기반 실행

### 대상

`@Tag("probe")`를 붙인 2개 클래스다. 모두 전용 `mysql:8.4.10` 컨테이너를 쓰고 Spring 컨텍스트·Redis를 쓰지 않는다.

| 클래스 | 테스트 |
|---|---:|
| `RewardNotificationDatabaseProbeTest` | 15 |
| `RewardNotificationMetadataProbeTest` | 21 |
| 합 | 36 |

두 클래스의 클래스 시간 합은 PR #6 실행에서 90.0초, develop push에서 79.0초, PR #7 실행 3회에서 75.8·84.7·50.9초이고, 전체 클래스 시간 합의 13.6~16.4%다.

두 클래스는 알림 기능(커밋 #722) 설계를 검증하려고 만든 실험 코드다. `RewardNotificationDatabaseProbeTest`의 주석이 `Experimental DDL only: not a production migration or a notification implementation.`이라고 밝힌다. 테스트 안에서 `reward_notification_eligible` 컬럼 추가(`ALGORITHM=INSTANT`)·메타데이터 락·DDL 중간 실패 후 Flyway 재실행·늦게 커밋된 ID 조회·EXPLAIN 같은 실험용 DDL을 실제 마이그레이션 V1~V88과 실제 원장 Entity(`TicketLedger`, `CommonTicketLedger`) 위에서 실행한다. 이 컬럼은 최종 운영 스키마(V90, `reward_notification_state` 등)에 들어가지 않았고, 운영 스키마는 `TicketRewardNotificationMigrationTest`가 검증한다. 따라서 이 테스트는 운영 코드의 회귀가 아니라 MySQL·Flyway 동작 가정을 확인한다.

### 변경

- `build.gradle`: `test` task가 `probe` 태그를 항상 제외한다. `probeTest` task가 `probe` 태그만 실행한다(`./gradlew probeTest`, 표준 출력을 켜 EXPLAIN 등 실험 출력을 본다).
- `.github/workflows/cicd.yml`: `Probe 테스트 범위 결정` 단계가 PR 병합 커밋의 첫 번째 부모와 비교해, 아래 경로 중 하나라도 바뀐 PR에서만 `Probe 테스트` 단계(`./gradlew probeTest`)를 실행한다. `develop`·`main` push는 항상 실행한다. 실패하면 `build/reports/tests/probeTest`도 `test-report` 아티팩트에 담는다. 실행했을 때는 `Probe 테스트 시간 요약` 단계가 클래스별 시간·컨테이너 기동 시간·테스트 수를 Actions 요약에 남기고, 결과 XML을 `probe-test-results` 아티팩트(7일)로 따로 올린다. `test-results`에 합치면 압축 구조가 바뀌어 3절의 `gh run download` 사용법이 깨지기 때문이다.

| 경로 | 이유 |
|---|---|
| `build.gradle` | Flyway 버전 변경 |
| `.github/workflows/cicd.yml` | 이 규칙 자체의 변경 |
| `src/main/resources/db/migration` | Probe가 V1~V88 위에서 동작하므로 마이그레이션 변경의 영향 |
| `src/main/java/kr/co/cking/ticket/domain` | Probe가 실제 원장 Entity를 사용 |
| `src/test/java/probe`, `src/test/java/**/*ProbeTest.java` | 테스트 자체의 변경. 두 클래스는 `mysql:8.4.10`을 코드에 직접 적어 전용 컨테이너를 띄우므로 MySQL 버전을 올리는 변경은 이 경로로 감지된다 |

`docker-compose.yml`은 목록에 넣지 않았다. Probe가 이 파일의 MySQL 이미지를 쓰지 않아 이 파일만 바뀐 PR에서 실행하면 바뀐 이미지가 아니라 기존 `mysql:8.4.10`으로 통과해 잘못된 신호를 준다.

### 검증

- 로컬 Docker: `probeTest` 결과 XML에 `scripts/test-time-summary.py`를 실행해 36건·클래스 2개·컨테이너 기동 3개가 요약되는 것을 확인했다. `./gradlew test --tests '*RewardNotification*ProbeTest'`는 `No tests found`로 제외되고, `./gradlew probeTest`는 36건이 모두 통과했다(56초).
- 경로 판정: 스크래치 저장소에서 병합 커밋을 만들어 `fetch-depth: 2` 얕은 복제로 확인했다. 문서·무관한 앱 코드·일반 테스트 변경은 건너뜀, 위 6개 경로 변경은 실행, push 이벤트는 실행.
- actionlint 1.7.12를 로컬 Docker로 실행해 종료 코드 0을 확인했다.

### 트레이드오프

- 위 경로가 아닌 변경(예: 알림 서비스 코드)은 PR에서 Probe를 실행하지 않는다. 문제가 있으면 develop push에서 발견된다.
- 경로 목록은 Probe가 의존하는 것에서 도출했다. Probe가 새 경로에 의존하게 되면 목록을 갱신해야 한다.
- `develop`·`main` push는 계속 Probe를 실행하므로 push의 `test` job은 줄지 않는다. 줄어드는 대상은 위 경로를 바꾸지 않는 PR이다(클래스 시간 기준 약 51~90초).
- 효과는 클래스 시간 합으로 확인한다. `test` job 전체 시간은 러너 편차가 커서(마이그레이션 조건부 실행 1절 참고) 단일 실행 비교로 확정하지 않는다.

### 적용 후 CI 결과

| 실행 | 변경 경로 | 판정 | `gradlew test` 단계 | `Probe 테스트` 단계 | `test` job | 러너 CPU |
|---|---|---|---:|---:|---:|---|
| PR #9 (run 50972310471) | `cicd.yml`, `build.gradle`, `*ProbeTest.java` 등 | Probe 실행: true | 9분 41초 | 1분 38초 | 11분 49초 | AMD EPYC 7763 |

- PR #9의 `test-results` 아티팩트는 클래스 596개·테스트 4141건이고 Probe 클래스가 없다(분리 전 전체 실행은 598 / 4177). `probe-test-results` 아티팩트는 클래스 2개·테스트 36건·클래스 시간 합 93초(`RewardNotificationDatabaseProbeTest` 76.3초, `RewardNotificationMetadataProbeTest` 16.4초)다.
- `Probe 테스트 시간 요약`과 `Probe 테스트 결과 XML 업로드` 단계가 동작했고, `test-results` 아티팩트의 구조는 그대로다.
- 이 실행은 경로가 바뀐 경우라 Probe가 돌았다. 건너뜀(Probe 단계 `skipped`) 결과는 문서만 바꾸는 PR로 확인해 아래에 이어서 기록한다.

## 3. MySQL 컨테이너 공유

### 대상

전용 `mysql:8.4.10` 컨테이너를 따로 띄우던 8개 클래스다(Probe 2개 제외). 클래스마다 컨테이너를 띄우면 CI에서 컨테이너당 6.4~9.9초가 든다. 기동 시간은 실행·러너에 따라 달라지며, PR #9 실행(run 50972310471, AMD EPYC 7763)에서는 8개 합 56.4초(6.4~8.3초)였다.

| 클래스 | 전용 데이터베이스 | 비고 |
|---|---|---|
| `EventPrizePersistenceTest` | `prize_test` | Hibernate `create-drop` |
| `TicketRewardNotificationMigrationTest` | `reward_migration` | 테스트 안에서 `reward_partial`도 생성 |
| `QuizJudgeStaleLockTest` | `judge_lock` | DB 락 동작 |
| `QuizCloseMigrationTest` | `close_migration` | |
| `QuizCreatorRevisionMigrationTest` | 테스트마다 자체 생성 | |
| `QuizGenerationContentReviewMigrationTest` | 테스트마다 자체 생성 | |
| `QuizCloseIntegrationTest` | `quiz_close_it` | Spring 연결(`@DynamicPropertySource`), 접속 계정 root |
| `QuizGenerationContentReviewIntegrationTest` | `quiz_review_it` | Spring 연결, 전용 계정 `cking`(이 DB 권한만) |

### 변경

- `src/test/java/kr/co/cking/support/SharedMySql.java`: JVM에서 MySQL 컨테이너를 한 번만 기동하고(`mysql:8.4.10`, root 비밀번호 `test`, utf8mb4, `--default-time-zone=+00:00`), 클래스가 `SharedMySql.container("<데이터베이스>")`로 자기 전용 빈 데이터베이스를 새로 만들어 받는다. 전용 계정이 필요하면 `container(데이터베이스, 계정, 비밀번호)`를 쓴다. 컨테이너는 JVM 종료 시 Testcontainers가 정리한다.
- 8개 클래스: `@Container`가 붙은 컨테이너 선언을 `SharedMySql.container(...)` 호출로 바꿨다. 기존 `MYSQL` 변수명을 유지해 나머지 코드는 그대로다.
- `QuizCloseIntegrationTest`: root 비밀번호 `root`를 `test`로, 데이터베이스 `cking`을 `quiz_close_it`으로 바꾸고 `@AfterAll`의 `MYSQL.stop()`을 제거했다(공유 컨테이너를 멈추면 안 된다).
- `QuizGenerationContentReviewIntegrationTest`: 데이터베이스를 `quiz_review_it`으로 바꾸고 `MYSQL.start()`를 제거했다.
- 시간대 옵션이 없던 5개 클래스도 `+00:00`을 쓰게 됐다. 이미지 기본값이 UTC라 동작은 같다.
- Probe 2개는 컨테이너를 재시작(`actualDedicatedMysqlRestartPreservesBoundaryDoneAndRetryMetadata`)하므로 전용 컨테이너를 유지한다.

### 검증

- 로컬 Docker: 대상 8개 클래스 62건이 모두 통과했다. 전체 4,141건은 새 MySQL에서 실패 0이다.
- 컨테이너 기동 로그(`Container … started in`)는 공유 전 12개·합계 42초에서 공유 후 5개·합계 8초로 줄었다(MySQL 8개가 1개). 로컬 Docker는 기동이 컨테이너당 약 4~5초로 CI(6.4~9.9초)보다 빨라서 절대값은 CI와 다르다.
- CI(PR #11, run 50990398913): 전체 4,141건과 Probe 36건이 통과했다.
  - **확인된 사실**: MySQL 컨테이너가 8개에서 1개로 줄어 기동 7회가 제거됐고, 컨테이너는 전체 12개에서 5개가 됐다.
  - **관측값**: PR #9(마이그레이션 포함 전체 실행, AMD EPYC 7763)는 컨테이너 12개 합 62.8초(MySQL 8개 56.4초, 평균 7.05초). PR #11(Intel Xeon Platinum 8573C)은 컨테이너 5개 합 16.3초(MySQL 1개 9.9초).
  - 두 값의 차이 46.5초는 **러너 CPU가 다른 두 실행의 단순 비교치**다. 기동 시간 자체에도 러너 편차가 있어(CI 관측 6.4~9.9초) 실제 절감 효과와 러너 차이가 섞여 있다. 같은 러너 기준(PR #9의 평균 7.05초)으로 7회 제거분을 계산하면 약 49초다. 이 때문에 `gradlew test` 단계와 클래스 시간 합은 효과 비교에 쓰지 않았다.
- 같은 DB로 전체 테스트를 두 번 실행하면 `mission` 테스트 5건이 잔여 데이터로 실패한다. 이 변경과 무관하며 [분석](ci-test-time-analysis.md) 4절에 기록했다.

### 트레이드오프

- `SharedMySql`은 `migration` 태그 클래스가 의존하는 공용 헬퍼라 1절의 변경 감지 경로에 넣었다. 헬퍼를 다른 경로로 옮기면 그 경로도 갱신해야 한다.
- 8개 클래스가 한 MySQL 서버를 나눠 쓴다. 서버 전역 설정을 바꾸거나 서버를 재시작하는 테스트는 공유 컨테이너를 쓰면 안 된다(Probe는 그래서 제외).
- 클래스끼리는 데이터베이스로 격리되지만 서버 자원(연결 수 등)은 공유한다. 직렬 실행이라 현재는 문제가 없다.
- 절감은 컨테이너 기동 로그로만 확인한다. 절감 크기는 제거한 기동 횟수(7회)에 그 환경의 컨테이너 기동 시간(6.4~9.9초)을 곱한 값이라 약 45~69초 범위에서 러너에 따라 달라진다. 사전 추정 약 60초와 관측 차이 46.5초의 간격에도 이 러너 편차가 섞여 있어 이전 측정이 컸다는 것만으로 설명할 수 없다. `test` job 전체 시간은 러너 편차가 커서 비교하지 않는다.

## 4. PR 테스트 샤딩

### 대상

PR의 `test` job은 [현황](ci-test-time.md)의 약 10분(PR #11 재실행 run 50996879498은 8분 3초) 중 준비 약 34초와 Gradle 기동·컴파일 약 51초를 뺀 나머지 약 312초가 테스트 본문이다. 본문은 클래스 596개를 한 JVM에서 직렬로 실행한다. 이를 여러 러너로 나눠 병렬로 돌린다.

JVM 안 병렬(`maxParallelForks`)은 DB·Redis를 공유해 데이터 격리 설계가 먼저 필요하다. job 단위 분할은 샤드마다 MySQL·Redis를 따로 띄우므로 그 문제가 없다.

### 변경

- `build.gradle`: `-PtestShard=i/N`(i는 1부터)을 받으면 최상위 클래스의 단순 이름 `String.hashCode()`를 N으로 나눈 나머지로 클래스를 나눠 i번째 몫만 실행한다. 속성이 없거나 N이 1이면 나누지 않고, 형식이 잘못되면 빌드가 실패한다.
- `cicd.yml`:
  - `test-shard`: 샤드 job. PR은 3개(`matrix.shard` 1~3), push는 1개(1/1, 전체 실행)다. 결과 아티팩트·리포트는 `test-results-<i>`, `test-report-<i>`로 나뉜다.
  - `probe-test`: Probe를 샤드와 병렬인 별도 job으로 분리했다. 범위 결정은 그대로이며, 실행하지 않는 PR은 Java·Gradle 준비 없이 끝난다. MySQL·Redis compose는 필요 없다(Testcontainers 사용).
  - `test`: 필수 상태 검사 이름을 유지하는 집계 job. 샤드와 Probe가 모두 성공해야 통과한다.
  - `concurrency`: job마다 두던 것을 워크플로 최상위 한 곳(PR은 `github.ref` 기준 취소, push는 `run_id`로 미취소)으로 올렸다. job별로 두면 새 커밋에 샤드만 취소되고 집계 job `test`가 `!cancelled()` 조건으로 실행돼 실패한다. 워크플로 전체가 취소되면 `cancelled()`가 true라 `test`도 건너뛴다.
- `src/test/resources/spring.properties`: `spring.test.context.cache.pause=never`(아래 원인).

### 분배 기준 선택

PR #11 재실행의 클래스 시간 합 321초를 기준으로 시뮬레이션했다. 가장 느린 샤드(초)다.

| 분할 | 클래스 전체 경로 해시 | 클래스 단순 이름 해시 | 이상적 균등 |
|---:|---:|---:|---:|
| 2 | 163 | 162 | 161 |
| 3 | 128 | 123 | 107 |
| 4 | 101 | 100 | 80 |

해시가 시간 정보 없이 나누므로 균등보다 느리다. 시간 정보를 쓰는 분배는 데이터가 낡아 갱신해야 해서 택하지 않았다. 3분할은 고정 비용(약 85초)이 샤드마다 들어가는 점과 균형이 맞아 택했다. 샤드 3개의 테스트 수는 1,208·1,502·1,431건으로 합이 전체 4,141건과 같다.

### 발견된 문제와 원인

샤딩 직후 로컬에서 샤드 1과 2가 각각 `CommonMissionCompletionServiceIntegrationTest` 1건, `CreatorSpaceShareE2EIntegrationTest` 2건 실패했다(둘 다 "EARN이 제한 시간 내 반영되지 않았습니다", 8초 대기). 단독 실행과 전체 실행은 통과했다.

원인은 컨슈머 코드가 아니라 **캐시된 테스트 컨텍스트의 정지·재시작**이다.

- Spring 테스트(7.0.9)는 다른 컨텍스트로 넘어갈 때 캐시된 컨텍스트를 정지하고 재사용할 때 다시 시작한다(기본 `always`).
- Stream 폴러가 막힘 읽기(대기 2초) 중일 때 컨테이너를 정지했다가 곧바로 재시작하면 폴링이 되살아나지 않는다. 다음 정지·시작 사이클에서야 다시 읽는다.
- 실패 실행의 시각(테스트 시작 기준): 컨텍스트 정지 −2.28초, 재시작 −1.82초(0.46초 간격), 메시지 발행 +0.05초, 테스트 실패 +8.09초, **같은 컨텍스트의 리스너가 +8.84초에 처리**했다. 처리 중 폴링 오류는 없었다.
- 라이브러리 컨테이너만으로 재현했다(`pollTimeout` 2초, 폴러 가동 후 정지, 지정 간격 뒤 재시작, 메시지 발행). 간격 0.5초·1초는 10초 안에 수신하지 못했고, 0.1초·1.5초·2.5초는 즉시 수신했다. 일부 간격만 실패하는 불안정이다.
- 샤딩으로 클래스 순서가 바뀌며 이 타이밍이 드러났다. 전체 실행은 우연히 피했을 뿐 샤딩 이전에도 있던 문제다. 운영은 컨텍스트를 재시작하지 않는다.

해결 후보를 로컬(새 DB·Redis)에서 비교했다.

| `spring.test.context.cache.pause` | 샤드 1 | 샤드 2 |
|---|---|---|
| `always`(기본) | 실패 | 실패 |
| `on_context_switch` | 실패 | 실패 |
| `never` | 통과 | 통과 |

`never`로 샤드 1·2·3을 다시 실행해 모두 통과했고(샤드 1·2는 두 번째), 샤딩 없는 전체 실행도 4,141건이 실패 0이었다.

### 검증

- 로컬 `never`: 샤드 1/3·2/3·3/3이 1분 22초·1분 29초·1분 38초에 통과했고 전체 실행은 3분 47초에 통과했다(로컬 Docker, 한 번씩).
- `actionlint` 통과.
- CI(PR #12, run 51538464387, 이 PR이 `cicd.yml`을 바꿔 마이그레이션·Probe를 건너뛰지 않은 전체 구성): 모든 job이 통과했다.

  | job | 시간 | 러너 CPU | 테스트 | `gradlew test` 단계 | 클래스 시간 합 |
  |---|---:|---|---:|---:|---:|
  | test shard 1 | 3분 20초 | AMD EPYC 9V45 | 1,208건 | 162초 | 128초 |
  | test shard 2 | 3분 34초 | Intel Xeon 6975P-C | 1,502건 | 175초 | 135초 |
  | test shard 3 | 4분 44초 | AMD EPYC 7763 | 1,431건 | 257초 | 201초 |
  | probe-test | 2분 34초 | - | 36건 | - | - |
  | test(집계) | 4초 | - | - | - | - |

  - 실행 전체(시작~종료)는 304초(5분 4초)다. 가장 느린 샤드 3에 집계 job이 이어졌고 Probe는 병렬이라 전체 시간에 영향이 없었다. 샤딩 전 `test` job은 PR과 develop push를 합쳐 7분 38초~12분 56초(평균 약 10분)였다. PR만 보면 7분 38초(마이그레이션 건너뜀, 1절)~11분 49초(전체 실행, 2절)이고 12분 56초는 develop push다. 단일 실행이라 효과 크기로 확정하지 않는다.
  - 샤드 합계는 4,141건으로 전체와 같고 실패·에러는 0이다. 샤드끼리 겹치거나 빠진 클래스는 없다.
  - 샤드 3이 느린 것은 이번에 가장 느린 CPU(EPYC 7763)에서 돈 영향이 커 보인다. 테스트 수는 샤드 2보다 적은데 클래스 시간 합이 더 컸다. 한 번의 실행으로는 해시 분배의 불균형과 러너 차이를 분리할 수 없다.
  - 샤드마다 MySQL·Redis 기동 17~26초와 Gradle 설정 3~8초가 반복됐다.
- CI(PR #12 두 번째 실행, run 51542048554, 문서 커밋 push, 같은 전체 구성): 모든 job이 통과했고 샤드 합계 4,141건에 실패·에러는 0이다.

  | job | 시간 | 러너 CPU | 테스트 | `gradlew test` 단계 | 클래스 시간 합 |
  |---|---:|---|---:|---:|---:|
  | test shard 1 | 3분 33초 | AMD EPYC 9V45 | 1,208건 | 171초 | 135초 |
  | test shard 2 | 3분 22초 | Intel Xeon 6975P-C | 1,502건 | 167초 | 130초 |
  | test shard 3 | 3분 54초 | AMD EPYC 9V45 | 1,431건 | 195초 | 159초 |
  | probe-test | 2분 42초 | - | 36건 | - | - |
  | test(집계) | 3초 | - | - | - | - |

  - 실행 전체는 250초(4분 10초)다. 첫 실행의 304초보다 짧았다.
  - 샤드 3의 클래스 시간 합은 첫 실행 201초(EPYC 7763)에서 159초(EPYC 9V45)로 줄었다. 같은 샤드가 다른 CPU에서 돌아 달라진 값이라 첫 실행에서 샤드 3이 느린 데 러너의 영향이 컸다는 해석과 일치한다. 두 실행의 CPU가 달라 같은 CPU끼리 비교한 것은 아니다.
  - 두 실행 모두 샤드 합계는 4,141건으로 전체와 같고 실패·에러는 0이다. 샤딩 전과 비교한 단축 폭은 실행 2번만의 관측이라 확정하지 않는다.
  - 아직 확인하지 못한 것: 여러 실행의 평균 효과, `never`의 장기 안정성. 네 번째 실행과 머지 후 develop push 시간은 [샤딩 적용 후 CI 관측](ci-test-time-sharding-observations.md)에 있다.

- CI 취소 동작(run 51547414184): 샤드가 도는 중에 새 커밋(`d533c51`)을 push하자 이전 실행이 `failure`가 아니라 `cancelled`로 끝났다. 샤드 3개·Probe·집계 job `test`가 모두 `cancelled`였고 집계 job은 실패하지 않았다. 워크플로 단위 `concurrency`가 의도대로 동작한다.

- CI(PR #12 세 번째 정상 실행, run 51552674283, healthcheck·재시도 수정 후 커밋 `3c87d89`): 모든 job이 통과했고 샤드 합계 4,141건에 실패·에러는 0이다.

  | job | 시간 | 러너 CPU | 테스트 | `gradlew test` 단계 | 클래스 시간 합 |
  |---|---:|---|---:|---:|---:|
  | test shard 1 | 3분 53초 | AMD EPYC 9V45 | 1,208건 | 194초 | 154초 |
  | test shard 2 | 5분 59초 | AMD EPYC 9V74 | 1,502건 | 306초 | 259초 |
  | test shard 3 | 4분 35초 | AMD EPYC 9V74 | 1,431건 | 235초 | 187초 |
  | probe-test | 2분 1초 | - | 36건 | - | - |
  | test(집계) | 3초 | - | - | - | - |

  - 실행 전체는 378초(6분 18초)로 세 실행 중 가장 길었다. 가장 느린 샤드 2가 5분 59초였고 클래스 시간 합이 두 번째 실행(130초)의 약 2배(259초)였다. 테스트 수는 같고 CPU는 달랐다(Xeon 6975P-C → EPYC 9V74). 러너 영향으로 보이나 같은 CPU끼리 비교하지 못해 확정하지 않는다.
  - 세 실행의 실행 전체는 304초·250초·378초이고 가장 느린 샤드가 매번 다른 러너에서 나왔다. 실행 전체가 가장 느린 샤드 하나에 좌우되므로 러너 편차가 그대로 반영된다. 세 번 모두 샤딩 전 평균(약 10분)보다 짧았으나 관측이 3번이라 효과 크기는 확정하지 않는다.
  - MySQL이 healthy가 되기까지 샤드 1·2·3이 10.5초·15.5초·10.5초였다. 모두 첫 검사(5초)가 아니라 이후 검사에서 healthy가 됐고 `DB 시간대 검증`은 재시도 없이 통과했다.

### MySQL 기동 경합

샤딩 후 세 번째 실행(run 51547475850)에서 샤드 1이 테스트 전 `DB 시간대 검증` 단계에서 `Can't connect to local MySQL server through socket`으로 실패했다. 실패한 job만 재실행(attempt 2)하자 8개 job이 모두 통과했다. 일시적 실패다.

- **CI 타임라인**: 실패한 시도는 MySQL `Waiting` 5.5초 만에 첫 healthcheck(간격 5초)에서 healthy가 됐고, 2.5초 뒤 접속이 거부됐다. 성공한 시도는 10.5초에 healthy가 됐다.
- **원인**: compose healthcheck가 `mysqladmin ping -h localhost`로 소켓에 묻는다. MySQL 이미지는 첫 기동에 초기화용 임시 서버를 띄웠다가 끄고 진짜 서버를 올리는데, 임시 서버도 소켓에는 응답해 healthy가 될 수 있다(`ping`은 접속이 거부돼도 서버가 살아 있으면 성공한다).
- **로컬 재현**(새 컨테이너, 같은 이미지): 소켓 ping은 기동 2.3~2.7초에 성공하지만 같은 시점에 쿼리(`select 1`)는 실패하고, 다시 모두 실패하는 구간을 지나 4.2~4.3초에 포트 ping과 쿼리가 함께 성공했다(3회). healthy 판정 시점의 쿼리 가능 여부는 기존 설정이 4회 모두 불가, 포트 방식이 4회 모두 가능했다.
- **변경**: `docker-compose.yml`의 healthcheck를 `-h 127.0.0.1`(포트)로 바꿨다. 임시 서버는 포트를 열지 않아 진짜 서버가 올라온 뒤에야 healthy가 된다. `DB 시간대 검증`은 접속 실패 시 3초 간격으로 최대 10번 시도한다(최초 1회 포함, 마지막 시도 뒤에는 기다리지 않고 바로 실패한다). 값이 UTC가 아니면(`NOT_UTC`) 재시도 없이 바로 실패한다.
- 이 경합은 샤딩 전에도 있었다. 샤딩으로 PR당 MySQL 기동이 1번에서 3번이 되어 걸릴 확률이 늘었다. 변경 후 CI 1회(run 51552674283)에서는 재발하지 않았다. 확률적 경합이라 1회로 해결을 확정하지는 않는다.

### 트레이드오프

- `never`는 캐시된 컨텍스트(최대 16개)의 폴러와 스케줄러가 계속 살아 있다. 이전 컨텍스트가 같은 스트림 메시지를 소비할 수 있어, 목 빈을 쓰는 컨텍스트가 메시지를 가로채면 다른 테스트가 불안정해질 가능성이 이론상 있다. 로컬 6회 실행(샤드 3개 + 재실행 2개 + 전체 1개)에서는 나타나지 않았으나 횟수가 적다. 문제가 보이면 운영 코드의 스트림 컨테이너 3개(`EarnStreamConfig`, `CommonEarnStreamConfig`, `SpendStreamConfig`)를 재시작에 안전하게 고치는 쪽을 검토한다.
- 샤드마다 JVM 예열과 컨텍스트 기동이 반복돼 시뮬레이션보다 이득이 작다. 고정 비용(약 85초)이 샤드마다 들어간다.
- 샤드 수는 `cicd.yml`의 `TEST_SHARDS`와 `matrix.shard` 두 곳에서 정한다. 바꿀 때 함께 고친다.
- 필수 상태 검사로 `test`를 쓰는 경우 이 이름은 집계 job이 유지한다. 샤드 job 이름(`test shard N`)을 필수 검사로 지정하지 않는다.
- 효과는 러너 편차가 커서 여러 실행의 평균으로만 판단한다.
