# CI 테스트 시간 개선: 테스트 구성과 기여도 분석

[CI 테스트 시간 개선](ci-test-time.md)의 후속으로, 지금 테스트가 어떤 방식으로 쓰였고 모두 필요한지를 클래스별 커버리지로 확인한 결과를 기록한다. 이 문서의 수치는 로컬 Docker(별도 MySQL 컨테이너)에서 측정했고, CI 러너와 시간 절대값이 다르다. 시간은 같은 실행 안에서의 상대 비교로만 쓴다.

## 1. 측정 방법

- `build.gradle`에 `jacoco` 플러그인을 추가했다. 에이전트는 `test` 태스크에 `-Pcoverage`(값 없음 또는 `true`)를 줄 때만 붙는다. 플러그인이 모든 Test 태스크에 에이전트를 기본으로 붙이므로 `probeTest`·`drawingMemoryTest`·`loadTest`는 따로 꺼 두었다. 평소 실행과 CI는 영향이 없다.
- `src/test/java/kr/co/cking/support/PerClassCoverageListener.java`가 테스트 클래스 하나가 끝날 때마다 JaCoCo 실행 데이터를 덤프하고 리셋해 `build/coverage-per-class/<클래스>.exec`에 남긴다. 측정 실행 전에 이 디렉터리를 비우므로 이전 실행의 파일이 섞이지 않는다. 클래스별로 어떤 운영 코드를 실행했는지 알 수 있다.
- `./gradlew jacocoTestReport`가 클래스별 파일을 합쳐 전체 커버리지 XML(`build/reports/jacoco/test/jacocoTestReport.xml`)을 만든다.
- 분석은 `.exec`를 직접 읽어 클래스별 실행 probe(JaCoCo가 코드에 심는 실행 표시 단위) 집합을 만들고, 다른 클래스가 실행하지 않은 probe(고유 probe)와 전체를 덮는 최소 클래스 집합(그리디 집합 커버)을 계산했다.
- 실행: `SPRING_DATASOURCE_URL`로 3307 포트의 MySQL을 가리키고 `./gradlew test -Pcoverage`. 로컬 3306의 개발 DB는 건드리지 않았다.

### 한계

- 커버리지는 우리 운영 코드를 실행했는지만 본다. 라이브러리·인프라 동작(연결 타임아웃, Redis 재연결, 락 대기)을 검증하는 테스트는 운영 코드 probe가 거의 없어도 필요하다.
- Spring 컨텍스트는 캐시되어 처음 쓰는 클래스에서만 기동되므로 기동 중 실행된 설정·빈 코드가 그 클래스의 고유 probe로 잡힌다.
- 같은 코드를 실행해도 검증하는 값과 경로가 다를 수 있다. 실행이 겹친다는 것은 삭제 근거가 아니라 검토 후보다.
- Probe 테스트(`probe` 태그)는 기본 `test`에서 빠져 있어 측정에 없다.

## 2. 결과

### 전체 커버리지

| 지표 | 커버 / 전체 | 비율 |
|---|---:|---:|
| 줄 | 18,129 / 19,426 | 93.3% |
| 분기 | 6,317 / 8,012 | 78.8% |
| 메서드 | 4,439 / 4,701 | 94.4% |
| 클래스 | 1,248 / 1,272 | 98.1% |

테스트 596개 클래스, 4,141건이 모두 통과했다(로컬 Docker, 에이전트 포함 5분 31초).

### 계층별 구성

| 종류 | 클래스 | 테스트 | 클래스 시간 | 그 계층만 실행한 probe |
|---|---:|---:|---:|---:|
| 순수 단위(Spring·컨테이너 없음) | 356 | 2,562 | 33초 | |
| 단위 + 컨테이너(마이그레이션·락 등) | 8 | 54 | 105초 | (단위와 합산) |
| `@SpringBootTest`(컨테이너 1개 포함) | 134 | 714 | 141초 | 4,505 (20.3%) |
| `@WebMvcTest` | 65 | 626 | 18초 | 1,502 (6.8%) |
| `@DataJpaTest`(컨테이너 1개 포함) | 33 | 185 | 26초 | 155 (0.7%) |

- 비교 기준은 전체 실행 probe 22,168개다. 단위 계층(컨테이너 포함)만 실행한 probe는 5,475개(24.7%)다.
- 통합 테스트(`@SpringBootTest`)를 빼면 운영 코드 20.3%가 어떤 테스트에서도 실행되지 않는다. 통합 테스트를 단위 테스트로 대체해도 같은 검증이 유지된다고 말할 근거는 없다.
- `@DataJpaTest`는 거의 전부 다른 계층이 실행하는 코드를 실행한다(단독 0.7%).

### 중복 실행 후보

전체 probe를 모두 덮는 최소 클래스 집합(그리디)은 596개 중 483개다. 집합 밖 113개 클래스(테스트 357건)는 다른 클래스가 같은 probe를 모두 실행한다.

| 종류 | 후보 클래스 | 테스트 | 클래스 시간 |
|---|---:|---:|---:|
| 순수 단위 | 47 | 137 | 3초 |
| 단위 + 컨테이너 | 4 | 11 | 40초 |
| `@SpringBootTest` | 43 | 108 | 25초 |
| `@DataJpaTest` | 15 | 72 | 7초 |
| `@WebMvcTest` | 4 | 29 | 1초 |
| 합 | 113 | 357 | 75초 |

- 후보의 클래스 시간 합은 전체(323초)의 23%이고, 이 중 컨테이너 4개 클래스(40초)는 [적용 기록](ci-test-time-applied.md) 3절 컨테이너 공유로 줄어드는 비용이다. 나머지 109개 클래스(346건)는 36초(11%)다.
- 시간 상위 후보와 성격은 이렇다.

| 클래스 | 시간 | 성격 |
|---|---:|---|
| `QuizGenerationContentReviewMigrationTest`, `QuizCreatorRevisionMigrationTest`, `QuizCloseMigrationTest` | 15.6·10.6·7.3초 | 마이그레이션 SQL 검증. 운영 코드가 아니라 SQL을 검증하므로 커버리지로 판단할 수 없음 |
| `QuizJudgeStaleLockTest` | 6.1초 | DB 락 동작 검증 |
| `StreamReadConnectionTimeoutIntegrationTest` | 3.1초 | Redis 연결 타임아웃 동작 검증. 운영 코드 probe 1개 |
| `QuizJudgeEvaluationIntegrationTest` | 2.5초 | 13건. 다른 통합 테스트가 같은 코드를 실행 |
| `ManagementPortTest` | 1.4초 | 관리 포트 설정 검증 |

시간 상위 후보 대부분은 우리 코드가 아니라 SQL·락·라이브러리·설정 동작을 검증하므로 커버리지 중복으로 삭제할 수 없다.

### 다른 테스트가 못 덮는 검증이 큰 클래스

고유 probe가 많은 상위: `CkingBackendApplicationTests` 736개(컨텍스트 첫 기동 영향), `ContentTagReviewIntegrationTest` 253개, `AbuseObservationEndToEndIntegrationTest` 247개, `OpenAiQuizJudgeTest` 226개(단위), `GeminiVisionAnalysisAdapterTest` 203개(단위).

## 3. 해석과 결론

1. **테스트가 모두 필요한지는 이 데이터로 "아니다"라고 할 수 없다.** 전체 줄 커버리지 93.3%를 596개 중 483개 클래스로 같게 얻을 수 있으나, 그 113개는 값·경로·라이브러리 동작을 검증할 수 있어 삭제 근거가 되지 않는다. 검토가 필요한 후보는 `@SpringBootTest` 43개·`@DataJpaTest` 15개 등 약 36초(11%) 규모이고 효과 대비 위험이 크다.
2. **"단위 테스트로 바꾸자"는 이 코드베이스에서 이득이 작다.** 순수 단위 테스트는 이미 2,562건이 33초(10%)다. 통합 테스트는 운영 코드 20.3%를 단독으로 실행해 대체할 수 없다.
3. **비용은 테스트 방식이 아니라 클래스별 고정 비용에서 나온다.** 컨테이너 기동, 컨텍스트 기동이 큰 부분이고, [적용 기록](ci-test-time-applied.md) 3절 컨테이너 공유가 그중 가장 확실한 항목이다.

## 4. 관찰: 같은 DB로 재실행하면 실패하는 테스트

같은 MySQL로 전체 테스트를 두 번째로 실행했을 때 `MissionInitializationServiceIntegrationTest`(2건), `MissionCompletionConcurrencyIntegrationTest`(2건), `MissionBackfillRunnerIntegrationTest`(1건)가 `creator.uk_creator_activity_name_normalized` 중복 키로 실패했다. 이 테스트들은 만든 데이터를 정리하지 않아 빈 DB를 가정한다. CI는 실행마다 새 MySQL이라 영향이 없고, 로컬에서 같은 DB로 반복 실행할 때만 문제가 된다. DB를 새로 만들면 4,141건이 모두 통과했다.
