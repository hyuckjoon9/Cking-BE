# 실험: 구독인증 VLM 전용 Executor 포화 측정과 개선

> 팀 프로젝트(Cking)가 끝난 뒤, 포트폴리오에 적어 둔 한계를 실제로 재고 고쳐 보는 개인 실험 브랜치다.
> `develop`(팀 작업 종료 시점)을 기준선으로 삼고, 이 브랜치에서만 변경한다.

## 왜 하는가

포트폴리오(CKING / 구독인증)에는 아래 설계와 한계가 적혀 있다.

- 이미지 검증·정규화 후 PENDING으로 저장하고 `202 Accepted`를 돌려준다. VLM 분석은 커밋 후 이벤트로 **전용 Executor**(core/max 2, 큐 20)에서 처리한다.
- 외부 VLM 호출이 막혀도 요청은 500ms 안에 반환된다. 처리 권한은 Token·lease·상태 조건(Fencing)으로 선점하고, 권한을 잃은 Worker의 늦은 결과 저장을 막는다.
- 포화되어 거절된 작업은 PENDING으로 남고, Recovery(기본 1분 주기)가 다시 제출한다. 늦어질 뿐 유실되지 않는다.
- **한계**: 테스트는 포화 경계를 풀 1, 큐 1로 줄여 검증했고, **기본값(core/max 2, 큐 20)의 부하는 측정하지 않았다.**

이 실험은 기본값이 실제 부하에서 어떻게 동작하는지 재고, 값과 Recovery 방식이 적절한지 확인한다.

## 알고 싶은 것

1. VLM 응답 지연이 늘 때 기본값(2/2/20)에서 큐가 차는 시점과 거절이 시작되는 제출률은 얼마인가.
2. 거절된 작업이 Recovery로 다시 처리되기까지 PENDING 상태로 머무는 시간(사용자가 체감하는 지연)은 얼마인가.
3. 풀·큐 크기, Recovery 주기, 거절 시 즉시 재제출 같은 대안을 비교하면 지연과 자원 사용은 어떻게 달라지는가. 후보는 아직 가설이다.
4. 기본값이 예상 트래픽에 충분하다면 그 근거를 숫자로 남긴다. 개선 없이 끝나도 결과다.

## 대상 코드

아직 코드를 읽기 전이라 아래는 출발점일 뿐이다. 읽으면서 고친다.

- `subscriptionverification/infrastructure/async/SubscriptionVerificationProcessingExecutorProperties` (core 2, max 2, queue 20)
- `subscriptionverification/application/SubscriptionVerificationProcessingExecutorTrigger` (`TaskRejectedException` 처리)
- `subscriptionverification/application/SubscriptionVerificationProcessingWorker`, `...ProcessingClaimService`
- `subscriptionverification/scheduler/SubscriptionVerificationRecoveryScheduler`, `application/SubscriptionVerificationRecoveryService` (기본 `interval-ms:60000`)
- 기존 테스트: `SubscriptionVerificationProcessingAsyncIntegrationTest`
- 정본 문서: `docs/domains/subscription-verification/README.md`, `processing.md`, `docs/operations/youtube-subscription-verification.md`

## 진행 방식

1. **측정(before)**: 실제 Gemini 대신 응답 지연을 조절할 수 있는 Fake VLM을 붙여, 제출률·지연별 포화 시점과 PENDING 체류 시간을 측정. 기준 커밋에 태그 `vlm-before`.
2. **원인 확인**: 포화 때 요청 경로와 Worker의 DB 커넥션·스레드 사용 확인.
3. **개선 후보 비교**: 한 번에 한 가지씩 적용하고 같은 시나리오로 재측정.
4. **최종 정리**: 채택한 설정에 태그 `vlm-after`.
5. **회귀**: 요청 500ms 이내 반환, Fencing 테스트(1개만 소유권 획득)를 포함한 기존 테스트가 통과해야 한다.

## 측정 원칙

- 외부 VLM 호출은 지연을 넣은 Fake로 대체한다. 실제 Gemini를 부하 대상으로 쓰지 않는다(비용·외부 한도 때문이고, 우리가 보려는 것은 내부 포화 동작이다).
- 로컬로 방향을 잡고, 필요하면 AWS 부하 테스트 환경에서 확정한다. 로컬 수치는 변화량으로만 해석한다.
- 시나리오마다 3회 측정해 중앙값을 쓴다.
- 기록: 측정 커밋 해시, Fake 지연 분포, 제출률, 풀·큐·Recovery 설정, 환경 스펙.

## 결과

아직 없음. 측정 후 이 아래에 표로 채운다.

| 시나리오 | before | after | 환경 | 커밋 |
|---|---|---|---|---|
| (미측정) | | | | |

## 정리

- 이 문서는 실험 브랜치 안에서만 의미가 있다. `develop`, `main`에는 머지하지 않는다.
- 글(Velog)로 몇 편을 쓸지는 정하지 않았다. 결과와 파고든 깊이에 따라 나중에 정한다.
