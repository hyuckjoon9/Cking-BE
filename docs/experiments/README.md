# 실험: 재추첨 락 경합 측정과 개선

> 팀 프로젝트(Cking)가 끝난 뒤, 포트폴리오에 적어 둔 한계를 실제로 재고 고쳐 보는 개인 실험 브랜치다.
> `develop`(팀 작업 종료 시점)을 기준선으로 삼고, 이 브랜치에서만 변경한다.

## 왜 하는가

포트폴리오(CKING / 재추첨)에는 아래 한계가 적혀 있다.

- 동시 재추첨 요청의 결원 중복 점유는 Event 행 비관적 락, 결원 고정, 멱등키 UNIQUE로 막았고 동시성 테스트로 정합성을 확인했다.
- 하지만 **락 대기시간은 재지 못했고**, 정합성만 검증했다. 처리량 검증은 따로 해야 한다.
- 정합성을 우선한 이유는 관리자 전용 API라 처리량보다 중복 점유 방지가 중요했기 때문이다.

이 실험은 그 판단이 실제로 맞았는지 숫자로 확인하는 것이 목적이다.

## 알고 싶은 것

1. 동시 재추첨 요청이 늘 때 Event 행 락 대기시간과 처리량은 어떻게 변하는가.
2. 락을 잡은 채 하는 일이 무엇이고, 그중 락 밖으로 뺄 수 있는 것이 있는가.
3. 개선하면 정합성(중복 점유 0건, 결원 초과 선정 0건)을 유지한 채 대기시간이 얼마나 줄어드는가.
4. 측정해 보니 문제가 없다면, "관리자 전용이라 정합성 우선"이라는 판단이 맞았음을 근거와 함께 남긴다. 개선 없이 끝나도 결과다.

## 대상 코드

아직 코드를 읽기 전이라 아래는 출발점일 뿐이다. 읽으면서 고친다.

- `redraw/application/RedrawRequestCreateService`, `RedrawRequestCreationPersistenceService` (생성, Event 행 `FOR UPDATE` 조회)
- `redraw/application/RedrawRequestExecutionService`, `RedrawRequestExecutionTransactionService`, `RedrawRequestReviewService` (`findByIdForUpdate`)
- 기존 동시성 테스트: `src/test/java/kr/co/cking/redraw/application/RedrawRequest*ConcurrencyIntegrationTest`
- 정본 문서: `docs/domains/redraw/README.md`, `docs/domains/redraw/api.md`
- 부하 테스트 기반: `loadtest/`, `docs/operations/loadtest.md`

## 진행 방식

1. **측정(before)**: 변경 없이 락 대기시간·처리량 측정. 기준 커밋에 태그 `redraw-before`.
2. **원인 확인**: 락을 잡고 있는 구간에서 무엇을 하는지 확인.
3. **개선**: 가설을 하나씩 적용. 변경마다 커밋을 나누고 측정 결과를 남긴다.
4. **재측정(after)**: 같은 환경·같은 시나리오로 측정. 최종 커밋에 태그 `redraw-after`.
5. **정합성 회귀**: 기존 동시성 테스트와 전체 테스트가 그대로 통과해야 한다.

## 측정 원칙

- 비교는 항상 **같은 머신·같은 스펙·같은 데이터·같은 시나리오**에서 코드만 바꿔 한다.
- 시나리오마다 3회 측정해 중앙값을 쓴다. 실행 사이에는 데이터를 처음 상태로 되돌린다.
- 로컬 Docker(MySQL, Redis)로 방향과 상대 변화량을 잡고, 글에 쓸 확정 수치만 AWS 부하 테스트 환경에서 잰다. 로컬 수치는 절대값이 아니라 변화량으로만 해석한다.
- 기록: 측정 커밋 해시, 시딩·시나리오 변수, 환경 스펙, 요약 결과.

## 결과

아직 없음. 측정 후 이 아래에 표로 채운다.

| 시나리오 | before | after | 환경 | 커밋 |
|---|---|---|---|---|
| (미측정) | | | | |

## 정리

- 이 문서는 실험 브랜치 안에서만 의미가 있다. `develop`, `main`에는 머지하지 않는다.
- 글(Velog)로 몇 편을 쓸지는 정하지 않았다. 결과와 파고든 깊이에 따라 나중에 정한다.
