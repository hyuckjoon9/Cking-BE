# 문서 인덱스

## 기본 문서

- [전체 API 인덱스](api-index.md): 외부 API와 내부 Service 호출을 찾는다.
- [공통 API 규약](common/api.md): 응답 형식, 사용자 식별, 멱등성, 오류 코드 배치 원칙과 공통 API를 확인한다.
- [Swagger UI 문서화 기준](common/api.md#swagger-ui-문서화): Controller 어노테이션으로 Swagger UI 설명을 작성하는 기준을 확인한다.
- [로컬 개발 가이드](common/local-development.md): 로컬 실행, 환경변수, 테스트, Docker 종료를 확인한다.
- [작업 흐름과 코드 구조](common/workflow-and-structure.md): 브랜치·PR 흐름, 패키지 구조와 코드 구조 원칙을 확인한다.
- [이미지 검증·정규화 공통 규칙](common/image.md): 업로드 이미지 형식·크기·정규화 공통 규칙과 도메인별 정책을 확인한다.
- [통합 작업단위 관리표](management/work-items.csv): 작업 배정·진척을 확인한다.
- [통합 RTM](management/rtm.csv): 요구사항 추적·릴리스 점검에 사용한다.
- [더미 데이터·운영 검증](operations/dummy-data-and-verification.md): 시딩 실행 조건과 Event·Ticket 운영 검증 범위를 확인한다.
- [YouTube 구독 인증 운영 검증](operations/youtube-subscription-verification.md): 결정론적 E2E와 실제 Gemini·S3 smoke 및 기능 활성화 기준을 확인한다.
- [부하 테스트 실행](operations/loadtest.md): 부하 테스트 환경에서 시딩·시나리오(예열·응모 한계·응모 지속·마감 직전 몰림·추첨)·정합성 검증 순서와 시작 잔액 계산을 확인한다.
- [롤링 배포와 마이그레이션 호환](operations/rolling-deploy.md): 옛 버전과 새 버전이 함께 도는 동안 지켜야 할 마이그레이션 규칙, CI 호환 검사, Flyway 잠금과 종료 설정을 확인한다.
- [CI 테스트 시간 개선](operations/ci-test-time.md): `test` job 시간 병목의 측정 결과, 측정 도구 사용법, 컨텍스트 캐시 크기 실험, 개선 후보와 진행 상태를 확인한다.
- [CI 테스트 시간 개선: 적용 기록](operations/ci-test-time-applied.md): 적용한 개선(마이그레이션 테스트 조건부 실행, Probe 테스트 경로 기반 실행, MySQL 컨테이너 공유, PR 테스트 샤딩)의 변경·검증·트레이드오프·측정 결과를 확인한다.
- [CI 테스트 시간 개선: 샤딩 적용 후 관측](operations/ci-test-time-sharding-observations.md): PR 샤딩 머지 전후 CI 실행 시간과 develop push 시간(샤드 1개 구성)을 확인한다.
- [CI 테스트 시간 개선: 테스트 구성과 기여도 분석](operations/ci-test-time-analysis.md): 클래스별 커버리지로 본 테스트 계층 구성, 중복 실행 후보, 측정 방법과 한계를 확인한다.

## 정본

- DB 스키마: `src/main/resources/db/migration/`
- 공통 오류 코드: `src/main/java/kr/co/cking/common/exception/CommonErrorCode.java`
- 도메인 오류 코드: 각 도메인의 `*ErrorCode.java`
- API 목록: 이 문서의 [전체 API 인덱스](api-index.md)

## 도메인 문서

`domains/<도메인>/README.md`와 `domains/<도메인>/api.md`는 해당 도메인 작업자가 처음 필요해질 때 추가한다. 책임, 소유 데이터, 상태 전이, 불변조건, 외부 API 계약처럼 코드만으로 파악하기 어려운 정보를 적는다.

- [Snapshot](domains/snapshot/README.md): 공식 후보 확정, 멱등 생성, Snapshot Hash 정규화 계약
- [Drawing](domains/drawing/README.md): 추첨 엔진 알고리즘과 당첨 결과 영속성 경계
- [가중 추첨 확률 분포 검증](domains/drawing/weighted-distribution-verification.md): 고정 Seed 회귀, 대량 시뮬레이션, 조건부·포함 확률과 통계 판정 기준
- [가중치 추첨 비교](domains/drawing/weighted-random-benchmark.md): 개발 전용 네 가지 비복원 선정 방식, 실행 및 실측 결과
- [가중 추첨 메모리·경계값 검증](domains/drawing/weighted-memory-boundaries.md): 대규모 long 가중치 회귀 테스트와 128MiB 힙 할당량 측정
- [Drawing 재현 검증 API](domains/drawing/verification-api.md): 원본 Seed 결정적 재현과 새 Seed 독립 재실행 검증
- [Drawing 실행·재시도·공개 API](domains/drawing/api.md): INITIAL 실행, 실패 Drawing 재시도·결과 공개 API 계약
- [Drawing 조회 API](domains/drawing/admin-query-api.md): INITIAL Drawing·Drawing 상세·당첨 결과 조회 API 계약
- [Redraw](domains/redraw/README.md): 재추첨 요청의 결원 고정·점유·멱등성 계약
- [Redraw API](domains/redraw/api.md): 관리자 재추첨 요청 생성 API 계약
- [Event](domains/event/README.md): 이벤트 조회·응모·마감의 외부 API와 내부 마감 계약
- [Ticket](domains/ticket/README.md): 응모권 조회·EARN·정합성 보정 계약
- [관리자 응모권 회귀 검증](domains/ticket/admin-regression-verification.md): TC-07 관리자 API·보정 검증 범위와 실행 방법
- [Stream](domains/stream/README.md): EARN·SPEND Consumer, PEL 회수, Dead Stream replay 계약
- [Stream API](domains/stream/api.md): 관리자 Dead Stream 목록 조회와 수동 replay API 계약
- [Winner](domains/winner/README.md): Winner 불변 원본과 운영 상태 전이·동시성 계약
- [Winner API](domains/winner/api.md): 공개 Winner 조회 API 계약
- [Notification](domains/notification/README.md): 인앱 알림 조회와 읽음 상태
- [Sanction](domains/sanction/README.md): 댓글 숨김 경고 누적과 기간제 댓글 작성 제한, 크리에이터의 스페이스 댓글 차단 정책
- [Sanction API](domains/sanction/api.md): 관리자 제재 목록·수동 제한·해제와 크리에이터 스페이스 댓글 차단 API 계약
- [Mission](domains/mission/README.md): 미션 완료 판정과 EARN 연동 경계
- [Mission API](domains/mission/api.md): 미션 완료 API 계약
- [웰컴 퀘스트 API](domains/mission/welcome-quest.md): 신규 회원 단계·독립 보너스의 상태 조회와 지급 계약
- [YouTube 구독 인증](domains/subscription-verification/README.md): 채널 설정, 이미지 제출, ONCE 인증과 보상 경계
- [YouTube 구독 인증 API](domains/subscription-verification/api.md): 채널 설정·Verification 제출 및 상태 조회 계약
- [YouTube 구독 인증 비동기 처리](domains/subscription-verification/processing.md): VLM 판정, Processing Claim과 Recovery 계약
- [Creator](domains/creator/README.md): 신청·승인, 승인 시 기본값으로 Creator Space 자동 생성 책임 경계
- [Creator 유사 추천 결과](domains/creator/similarity-recommendation.md): LLM 후보 묶음 검증, 세대 이력·현재 포인터와 저장 결과 공개 조회 계약
- [추천 행동 수집 API](domains/creator/recommendation-events.md): 추천 응답 스냅샷, 노출·클릭 수집, 신규 팔로우 귀속과 FE 지침
- [추천 행동 운영](operations/creator-recommendation-events.md): 실패 격리, 지표 SQL, 보존과 삭제
- [Creator Space API](domains/creator/space-api.md): Creator Space 조회, 홈·프로필 수정, 커스텀 slug 변경 API 계약
- [Creator Space slug 정책](domains/creator/space-slug-policy.md): 자동·커스텀 slug 형식, 예약어, 중복, 자동 slug 충돌 처리
- [Auth](domains/auth/README.md): OAuth2, Access JWT, Login Code와 인증·인가 책임 경계
- [Auth API](domains/auth/api.md): OAuth 로그인과 Login Code 기반 Access JWT 교환 계약
- [Member](domains/member/README.md): 공개 닉네임의 형식·중복·변경·복귀 정책
- [Member API](domains/member/api.md): 현재 사용자 프로필과 닉네임 상태 조회 계약
- [관리자 백오피스 통합 검증](domains/auth/admin-backoffice-verification.md): 관리자 인증·CORS·운영 API 연결 검증 범위와 프런트엔드 연동 조건
- [Calendar](domains/calendar/README.md): 크리에이터 일정과 Event 분리 경계
- [Calendar API](domains/calendar/api.md): 크리에이터 일정 CRUD·공개 조회 API 계약
- [Follow](domains/follow/README.md): 크리에이터 팔로우 관계와 다른 도메인용 팔로우 여부 조회 경계
- [Follow API](domains/follow/api.md): 팔로우·언팔로우·팔로우 여부·내 팔로우 목록 API 계약
- [Interest](domains/interest/README.md): 관심 분야 분류체계(버전·해시) 저장과 canonical 해시 규칙
- [Interest API](domains/interest/api.md): 선택 가능한 관심 분야 목록 조회 API 계약
- [Post](domains/post/README.md): Creator Space 게시글 공개 범위, 이미지 업로드 기록 상태와 정리 규칙
- [Post API](domains/post/api.md): 게시글 작성·수정·삭제, 이미지 업로드, 공개 조회 API 계약
- [Post Comment API](domains/post/comment-api.md): 게시글 댓글 조회·작성·수정·삭제 API 계약
- [AI Quiz](domains/quiz/README.md): 비동기 생성·GPT Judge 평가, 불변 revision·결과, Creator 승인·게시와 해시 검증
- [AI Quiz API](domains/quiz/api.md): Creator Quiz 조회·승인·거절·게시·게시 취소와 공개 조회 API 계약
- [Creator 문항 구성](domains/quiz/composition-api.md): 선택·수동 편집·책임 승인, 멱등성·계보 계약
- [Fan Quiz 응시](domains/quiz/attempt-api.md): JWT 답안 제출·서버 채점·본인 결과·보상 연동 경계
- [Quiz Judge API](domains/quiz/judge-api.md): Creator 평가 요청·조회, attempt·멱등성·실패 코드
- [Quiz 원문 검토 API](domains/quiz/content-review-api.md): 진행 중 생성 작업 조회, Grounding 원문 확정·검토 취소, 권한·멱등성·동시성
- [Quiz Judge 검증 목록](domains/quiz/judge-verification.md): #529 완료 조건별 구현·테스트와 로컬/CI 검증 경계
- [AI Quiz 서비스 연결 설계](domains/quiz/integration-design.md): 생성·Grounding·Judge·승인·게시 책임 경계와 후속 작업 분리
- [비정상 행동 탐지](domains/abuse-detection/README.md): Mission·Entry 행동 패턴 탐지, Redis feature, Evidence와 Fail Open 계약
- [YouTube 구독 인증 어뷰징 관측](domains/abuse-detection/youtube-subscription.md): 제출·이미지 재사용·음성 판정 Rule과 Fail Open 계약
- [비정상 행동 탐지 API](domains/abuse-detection/api.md): 관리자 Detection 목록·상세·검토 API 계약

빈 도메인 문서나 디렉터리는 미리 만들지 않는다. 문서는 원칙적으로 300줄 이하로 유지하며, 이를 넘으면 관심사별 파일로 분리한다(루트 `README.md` 제외).
