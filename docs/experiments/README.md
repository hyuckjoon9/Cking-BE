# 실험: 이상탐지 Cooldown의 Redis·MySQL 비일관 구간 분석과 개선

> 팀 프로젝트(Cking)가 끝난 뒤, 포트폴리오에 적어 둔 한계를 실제로 재고 고쳐 보는 개인 실험 브랜치다.
> `develop`(팀 작업 종료 시점)을 기준선으로 삼고, 이 브랜치에서만 변경한다.

## 왜 하는가

포트폴리오(CKING / 이상탐지)에는 아래 설계와 한계가 적혀 있다.

- 탐지 판정은 Redis ZSET + Lua Sliding Window, 중복 탐지 억제는 `SET NX EX` + UUID Token의 Cooldown Lease, 탐지 기록은 MySQL에 저장한다.
- 동시 Lease 요청 32건 중 1건만 획득, 동시 탐지 저장 16건 중 1건만 저장됨을 통합 테스트로 확인했다.
- 저장이 실패하면 Cooldown을 소유 Token일 때만 해제(Lua)해서 "기록은 없는데 Cooldown만 남는" 상태를 막는다.
- **한계**: Redis와 MySQL은 한 트랜잭션이 아니다. 해제까지 실패하거나, 해제 전에 프로세스가 종료되면 Cooldown이 TTL(기준 구간의 2배)까지 남는다. 이 구간을 TTL로 한정하는 것으로 대응했고, 탐지는 차단이 아니라 근거 기록이라 사용자 불이익은 없다고 판단했다.

이 실험은 그 "TTL로 한정"이 실제로 어느 정도 크기의 구멍인지 재고, 줄일 수 있는지 확인한다.

## 알고 싶은 것

1. 실패 주입(MySQL 저장 실패, 해제 호출 실패, 프로세스 강제 종료) 시 Cooldown이 남는 시간과 그동안 놓치는 탐지 건수는 얼마인가.
2. 놓친 탐지가 실제로 문제가 되는 조건(탐지 빈도, TTL 길이)은 어떤 때인가.
3. 두 저장소 사이의 구간을 줄이는 대안과 현재 설계를 비교하면 어떤가. 후보는 아직 가설이다: 저장 성공 후 Cooldown 확정(순서 변경), 저장 실패 시 재시도, Outbox 형태의 보상 등.
4. 대안이 복잡도 대비 얻는 것이 없다면, 현재 설계가 충분한 이유를 근거와 함께 남긴다. 개선 없이 끝나도 결과다.

## 대상 코드

아직 코드를 읽기 전이라 아래는 출발점일 뿐이다. 읽으면서 고친다.

- `abuse/infrastructure/redis/RedisAbuseCooldownStore`, `AbuseSlidingWindowRedisCounter`, `AbuseSlidingWindowLuaConfig`, `AbuseRedisKeys`
- `abuse/application/DefaultAbuseDetectionRecorder`, `AbuseDetectionPersistenceService`
- 기존 테스트: `abuse/infrastructure/redis/RedisAbuseCooldownStoreIntegrationTest`, `abuse/application/DefaultAbuseDetectionRecorderIntegrationTest`
- 정본 문서: `docs/domains/abuse-detection/README.md`, `calibration.md`

## 진행 방식

1. **측정(before)**: 실패 주입 시나리오를 테스트(Testcontainers)로 만들어 현재 동작을 측정. 기준 커밋에 태그 `abuse-before`.
2. **영향 추정**: 비일관 구간의 길이와 놓친 탐지 건수를 정리.
3. **개선 후보 비교**: 후보를 하나씩 적용하고 같은 시나리오로 재측정. 변경마다 커밋을 나눈다.
4. **최종 정리**: 채택한 방식에 태그 `abuse-after`.
5. **회귀**: 기존 동시성 테스트(Lease 32→1, 저장 16→1)와 전체 테스트가 통과해야 한다.

## 측정 원칙

- 이 과제는 장애 주입이 핵심이라 로컬(Testcontainers)이 오히려 적합하다. AWS는 필요하지 않을 가능성이 높다.
- 같은 시나리오·같은 설정에서 코드만 바꿔 비교한다. 시간 의존 값(TTL)은 설정을 기록한다.
- 기록: 측정 커밋 해시, 주입한 실패의 종류와 타이밍, 결과 요약.

## 결과

아직 없음. 측정 후 이 아래에 표로 채운다.

| 시나리오 | before | after | 환경 | 커밋 |
|---|---|---|---|---|
| (미측정) | | | | |

## 정리

- 이 문서는 실험 브랜치 안에서만 의미가 있다. `develop`, `main`에는 머지하지 않는다.
- 글(Velog)로 몇 편을 쓸지는 정하지 않았다. 결과와 파고든 깊이에 따라 나중에 정한다.
