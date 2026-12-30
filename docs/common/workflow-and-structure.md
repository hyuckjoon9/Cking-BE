# 작업 흐름과 코드 구조

브랜치·PR 흐름과 패키지 구조를 안내합니다. 로컬 실행은 [로컬 개발 가이드](local-development.md)를 봅니다.

## 작업 흐름

기본 개발 흐름은 다음과 같습니다.

```text
Issue 생성
↓
develop 최신화
↓
작업 브랜치 생성
↓
개발
↓
Commit
↓
Push
↓
Pull Request → develop
↓
Review
↓
Merge
```

작업 완료 후:

```bash
git add .
git commit -m "feat: 작업 내용"
git push -u origin 현재브랜치명
```

PR의 Base Branch는 `develop`으로 지정합니다.

저장소 작업 지침은 [AGENTS.md](../../AGENTS.md)를 참고합니다.

---

## 코드 구조

최상위 패키지는 도메인 단위로 나눕니다.

```text
kr.co.cking
├── common/         공통 응답·예외·설정, 이미지 정규화·저장소
├── auth/           OAuth2 로그인, Access JWT, Login Code
├── member/         회원, 닉네임·프로필 이미지
├── creator/        Creator, 권한 신청·승인, Creator Space, 유사 추천 결과·행동 수집
├── recommendation/ 추천 자격·공통 규칙
├── follow/         크리에이터 팔로우
├── interest/       회원 관심 분야 분류체계·선택, 관심 분야 추천 후보
├── post/           Creator Space 게시글·댓글
├── sanction/       댓글 제재, 스페이스 댓글 차단
├── upload/         이미지 업로드 기록·파이프라인
├── calendar/       크리에이터 일정, 개인 캘린더
├── mission/        출석·좋아요·공용 미션, 웰컴 퀘스트, 미션 완료 판정
├── subscriptionverification/  YouTube 구독 인증
├── quiz/           AI 퀴즈 생성, Judge 평가, 승인·게시, 팬 응시·채점
├── ticket/         응모권 Balance·Ledger, 적립·차감
├── event/          Event 생명주기, 응모, 마감
├── snapshot/       공식 Snapshot 생성·검증
├── drawing/        추첨 실행, 재현 검증, 공개
├── winner/         당첨 결과와 운영 상태
├── redraw/         재추첨 요청과 실행 이력
├── notification/   인앱 알림
├── stream/         Redis Stream Consumer, Dead Stream
├── abuse/          비정상 행동 탐지
└── support/        마스킹 등 도메인에 속하지 않는 보조 기능
```

각 도메인 내부는 기본적으로 다음 구조를 사용합니다.

```text
presentation
application
domain
repository
```

주기 실행이 필요한 도메인은 `scheduler`를 추가합니다.

그 아래 세분화는 파일이 늘어났을 때 담당자가 나눕니다.

### 코드 구조 원칙

* 다른 도메인의 Entity·Repository를 통해 상태를 직접 변경하지 않습니다.
* 도메인 간 상태 변경은 해당 도메인의 Service를 통해 수행합니다.
* 도메인 간 참조는 Entity 객체가 아닌 ID를 사용합니다.
* 조회 최적화가 필요한 경우 QueryRepository·Projection을 사용할 수 있습니다.
* Event 상태 변경은 `EventCommandService`를 통해서만 수행합니다.

공통 응답과 예외 처리는 `common` 패키지에서 관리합니다.

도메인별 ErrorCode는 공통 `ErrorCode` 인터페이스를 구현한 enum으로 정의합니다.
