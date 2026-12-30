<div align="center">

<img src="docs/readme/cking-logo.png" alt="Cking" width="380">

### 크리에이터와 팬을 잇는 팬 참여형 이벤트 플랫폼

미션으로 응모권을 모으고, 이벤트에 응모하고, **누구나 검증할 수 있는 추첨**으로 당첨자를 정합니다.

[![서비스 종료](https://img.shields.io/badge/SERVICE_ENDED-cking.co.kr-6B7280?style=for-the-badge&logo=googlechrome&logoColor=white)](https://cking.co.kr)
[![서비스 시연 영상](https://img.shields.io/badge/DEMO-YouTube-D62D52?style=for-the-badge&logo=youtube&logoColor=white)](https://youtu.be/WEKKLaadHcM)

서비스는 종료되었습니다. 시연은 DEMO 영상에서 볼 수 있습니다.

[프론트엔드 저장소](https://github.com/URECA-Cking/Cking-FE) · [인프라 저장소](https://github.com/URECA-Cking/Cking-Infra) · [조직 프로필](https://github.com/URECA-Cking) · [문서 모음](#문서-모음)

<br>

![Java](https://img.shields.io/badge/Java_21-27354A?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.1.1-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL_8.4-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis_7.2-DC382D?style=flat-square&logo=redis&logoColor=white)
![Redis Streams](https://img.shields.io/badge/Redis_Streams-BA3040?style=flat-square&logo=redis&logoColor=white)
![Gemini](https://img.shields.io/badge/Google_Gemini-7061AD?style=flat-square&logo=googlegemini&logoColor=white)
![AWS](https://img.shields.io/badge/AWS-232F3E?style=flat-square&logo=amazonaws&logoColor=white)
![Terraform](https://img.shields.io/badge/Terraform-7B42BC?style=flat-square&logo=terraform&logoColor=white)

<br>

<img src="docs/readme/cking-name-meaning.png" alt="Creator + King, Creator + Docking을 표현한 Cking 캐릭터" width="560">

</div>

<br>

<p align="center">
<a href="#프로젝트-소개">소개</a> ·
<a href="#화면">화면</a> ·
<a href="#서비스-전체-동작-흐름">동작 흐름</a> ·
<a href="#핵심-설계">핵심 설계</a> ·
<a href="#검증과-측정">검증·측정</a> ·
<a href="#시스템-아키텍처--배포">아키텍처</a> ·
<a href="#기술-스택">기술 스택</a> ·
<a href="#erd">ERD</a> ·
<a href="#api-요약">API</a> ·
<a href="#실행-방법">실행 방법</a> ·
<a href="#문서-모음">문서</a> ·
<a href="#팀원">팀</a>
</p>

<br>

## 프로젝트 소개

SNS 곳곳에 흩어진 크리에이터 콘텐츠와 이벤트를 한곳에서 탐색하고, 팬의 참여를 미션·응모권·추첨으로 연결하는 **Cking**의 백엔드 저장소입니다. LG 유플러스 유레카 최종 프로젝트로 진행했습니다.

크리에이터는 전용 Space에서 콘텐츠와 일정을 운영하고 이벤트를 개최하며, 팬은 관심 있는 크리에이터를 도킹하고 미션을 수행해 이벤트에 참여합니다.

<p align="center"><img src="docs/readme/service-overview.png" alt="Cking 서비스 소개 및 AI 확장 기능 개요" width="900"></p>

| 응모권 처리 | 추첨 검증 | AI 기능 |
| :---: | :---: | :---: |
| **Redis Lua + Streams**<br><sub>적립·차감은 원자 처리, DB 반영은 비동기</sub> | **Snapshot · Seed · Hash**<br><sub>입력과 결과를 다시 계산해 검증</sub> | **4가지**<br><sub>추천 · 댓글 필터링 · 구독 인증 · 퀴즈</sub> |

### 세 가지 문제, 세 가지 방향

| 문제 | | 방향 |
| --- | :---: | --- |
| **중복·유실** — 같은 요청이 다시 오거나 서버가 중간에 죽어도 응모권이 두 번 지급되거나 사라지면 안 됨 | → | **원자 처리와 재처리** — `requestId` 멱등성, Redis Lua 한 번에 검증·반영, Stream·PEL·Dead Stream으로 복구 |
| **공정성 의심** — 추첨 결과를 운영자가 바꿨다는 의심을 풀 방법이 없음 | → | **고정과 재현** — 마감 시점의 후보를 Snapshot으로 고정하고 Seed·Hash로 같은 결과가 나오는지 검증 |
| **어뷰징과 운영 부담** — 반복 적립, 부적절한 댓글, 허위 구독 인증 | → | **자동 탐지와 사람 검토** — 이상 행동 탐지, AI 댓글 필터링, VLM 구독 인증에 관리자 검토를 연결 |

<br>

## 화면

<p align="center"><img src="docs/readme/features-ui.png" alt="응모권 획득, 이벤트 응모, 당첨 결과 알림, 맞춤 추천, 댓글 필터링, YouTube 구독 인증, AI 퀴즈 UI" width="900"></p>

<br>

## 서비스 전체 동작 흐름

<p align="center"><img src="docs/readme/service-flow.png" alt="팬·크리에이터·관리자의 서비스 전체 동작 흐름" width="900"></p>

| 구분 | 주요 흐름 |
|:---:|---|
| **팬** | 크리에이터 탐색·도킹 → 미션 수행 및 응모권 획득 → 이벤트 응모·당첨 확인 |
| **크리에이터** | Creator Space에서 콘텐츠·일정·미션·퀴즈 운영 → 이벤트 개설·승인 요청 → 진행 현황 및 결과 확인 |
| **관리자** | 크리에이터·이벤트 심사 및 운영 → 마감·Snapshot·추첨·결과 공개 관리 |

<br>

## 핵심 설계

### 1. 응모권 획득 · 차감

- **멱등성**: `requestId`와 요청 fingerprint로 재전송을 판별합니다. 같은 ID에 내용이 다르면 충돌로 거절합니다.
- **중복 보상 차단**: 사용자·미션·보상 기간 단위 Guard로 서로 다른 요청 ID의 중복 보상도 막습니다.
- **한 번에 처리**: Guard 확인, Redis 잔액 증가, EARN Stream 발행을 하나의 Lua 실행에 묶고, XADD가 실패하면 변경한 잔액과 예약 상태를 되돌립니다.
- **비동기 영속화**: Consumer가 완료 이력·Ledger·잔액을 한 트랜잭션으로 저장하고 커밋 뒤 XACK합니다. 실패 메시지는 PEL 회수·재처리, Dead Stream으로 추적합니다. → [Ticket](docs/domains/ticket/README.md), [Stream](docs/domains/stream/README.md)

### 2. 이벤트 응모

Redis Lua에서 이벤트 Gate·종료 시각·응모권 잔액을 검증하고 차감과 SPEND Stream 발행을 한 번에 처리합니다. 같은 `requestId`·같은 요청은 기존 결과를 돌려줘 추가 차감을 막고, 마감 시에는 cutoff 이전에 승인된 응모의 DB 반영 완료를 기다립니다. → [Event](docs/domains/event/README.md)

### 3. 마감 · Snapshot · 추첨

- **상태 전이**: `OPEN → CLOSING → CLOSED`에서 Gate 차단과 Stream cutoff를 확정하고, Drain이 끝나면 공식 Snapshot을 만듭니다.
- **고정**: 후보·상품을 고정한 Snapshot과 Seed를 저장합니다.
- **가중 추첨**: 응모권 비례 가중 추첨에 Fenwick Tree를 쓰고 당첨자는 비복원으로 뽑습니다.
- **검증**: Snapshot·Input·Result Hash로 입력과 결과를 검증하며, 결과 공개와 당첨 알림은 같은 트랜잭션으로 처리합니다.
- **재추첨**: 기존 Snapshot과 새 Seed를 사용합니다. → [Snapshot](docs/domains/snapshot/README.md), [Drawing](docs/domains/drawing/README.md), [Redraw](docs/domains/redraw/README.md)

### 4. 맞춤 크리에이터 추천

Creator 소개를 BGE-M3로 임베딩하고 GPT 분야 태그를 조합해 후보를 미리 만들어 저장합니다. 조회 때는 관심사·도킹 신호를 반영하며, 후보 생성과 실시간 조회를 나눴습니다. → [추천](docs/domains/creator/similarity-recommendation.md)

### 5. AI 댓글 필터링

댓글 저장 뒤 비동기로 규칙 검사와 문맥 분류를 돌려 개인정보·욕설·스팸을 막습니다. 수정으로 재판정을 피하지 못하게 하고, 실패는 재시도하며 관리자가 조회할 수 있습니다. → [댓글](docs/domains/post/README.md)

### 6. YouTube 구독 인증 · AI 퀴즈

- **구독 인증**: 구독 화면을 VLM으로 분석하고 서버 정책으로 최종 승인합니다. Processing Claim·고정 보상 요청 ID·Recovery로 중복 지급을 막습니다. → [구독 인증](docs/domains/subscription-verification/README.md)
- **AI 퀴즈**: 영상 원문 추출·문항 생성(Gemini), 7가지 기준의 GPT Judge 평가, Creator 승인·게시, 팬 응시·서버 채점·보상까지 이어집니다. → [AI Quiz](docs/domains/quiz/README.md)

### 7. 비정상 행동 탐지

Redis Lua로 최근 행동을 집계해 반복 요청·잔액 부족·빠른 적립 후 사용 같은 패턴을 찾고, MySQL Evidence와 관리자 검토 이력을 남깁니다. 탐지가 실패해도 서비스는 계속되는 Fail Open입니다. → [이상 탐지](docs/domains/abuse-detection/README.md)

<br>

## 검증과 측정

기능마다 검증 방법과 측정 조건을 문서로 남겼습니다.

| 주제 | 내용 | 문서 |
| --- | --- | --- |
| **추첨 분포** | 고정 Seed 회귀, 대량 시뮬레이션, 조건부·포함 확률의 통계 판정 | [분포 검증](docs/domains/drawing/weighted-distribution-verification.md) |
| **추첨 방식 비교** | 네 가지 비복원 선정 방식을 같은 입력으로 비교 | [가중치 추첨 비교](docs/domains/drawing/weighted-random-benchmark.md) |
| **메모리·경계값** | 대규모 가중치 회귀와 128MiB 힙 할당량 | [메모리 검증](docs/domains/drawing/weighted-memory-boundaries.md) |
| **부하 테스트** | k6로 응모 한계·지속·마감 직전 몰림·추첨 시나리오와 정합성 대조 | [부하 테스트](docs/operations/loadtest.md) |
| **CI 테스트 시간** | 병목 측정, 마이그레이션 테스트 조건부 실행, 테스트 샤딩 | [CI 테스트 시간](docs/operations/ci-test-time.md) |
| **롤링 배포** | 옛·새 버전이 함께 도는 동안의 마이그레이션 호환 규칙과 CI 검사 | [롤링 배포](docs/operations/rolling-deploy.md) |

<br>

## 시스템 아키텍처 · 배포

<p align="center"><img src="docs/readme/system-architecture.png" alt="Cking 시스템 아키텍처" width="1000"></p>

| 구성 | 내용 |
| --- | --- |
| 실시간 처리 | Spring Boot API와 Redis Lua로 응모권 적립·차감, 중복 요청 검증, 이벤트 Gate 검사를 원자적으로 처리 |
| 비동기 영속화 | Redis Streams의 EARN·SPEND 이벤트를 Consumer가 처리하고 DB 커밋 후 XACK, 실패 시 재처리 |
| 운영·확장 | 마감·Snapshot·추첨·정합성 복구를 도메인별로 분리, Python 추천 배치와 비동기 AI 처리 파이프라인 연동 |

<p align="center"><img src="docs/readme/infrastructure-architecture.png" alt="Cking AWS 인프라 아키텍처" width="1000"></p>

| 구성 | 내용 |
| --- | --- |
| 서비스 운영 | ALB·WAF 뒤 두 가용 영역의 앱 서버(Auto Scaling 2~4대), RDS MySQL 다중 AZ, ElastiCache(Valkey) 복제 노드 |
| 배포 | GitHub Actions가 이미지를 GHCR에 올리고 앱 서버를 교체, 프론트엔드는 S3·CloudFront |
| 관측 | 서버마다 Alloy가 지표·로그를 Prometheus·Loki로 전송, Grafana·CloudWatch 경보는 Slack과 AI 진단 Lambda로 전달 |

인프라 코드와 설계는 [Cking-Infra](https://github.com/URECA-Cking/Cking-Infra)에 있습니다.

<br>

## 기술 스택

| 구분 | 사용 기술 |
|:---|:---|
| **Backend** | ![Java 21](https://img.shields.io/badge/Java_21-27354A?style=flat-square&logo=openjdk&logoColor=white) ![Spring Boot 4.1.1](https://img.shields.io/badge/Spring_Boot_4.1.1-6DB33F?style=flat-square&logo=springboot&logoColor=white) ![Spring Security](https://img.shields.io/badge/Spring_Security-438A28?style=flat-square&logo=springsecurity&logoColor=white) ![Spring Data JPA](https://img.shields.io/badge/Spring_Data_JPA-315D32?style=flat-square&logo=spring&logoColor=white) ![OAuth2](https://img.shields.io/badge/OAuth2-49576C?style=flat-square) ![JWT](https://img.shields.io/badge/JWT-405A79?style=flat-square&logo=jsonwebtokens&logoColor=white) |
| **Data / Messaging** | ![MySQL 8.4](https://img.shields.io/badge/MySQL_8.4-4479A1?style=flat-square&logo=mysql&logoColor=white) ![Redis 7.2](https://img.shields.io/badge/Redis_7.2-DC382D?style=flat-square&logo=redis&logoColor=white) ![Redis Lua](https://img.shields.io/badge/Redis_Lua-B91C46?style=flat-square&logo=redis&logoColor=white) ![Redis Streams](https://img.shields.io/badge/Redis_Streams-BA3040?style=flat-square&logo=redis&logoColor=white) ![Flyway](https://img.shields.io/badge/Flyway-CC0200?style=flat-square&logo=flyway&logoColor=white) |
| **AI / Recommendation** | ![Google Gemini](https://img.shields.io/badge/Google_Gemini-7061AD?style=flat-square&logo=googlegemini&logoColor=white) ![OpenAI](https://img.shields.io/badge/OpenAI-232F36?style=flat-square&logo=openai&logoColor=white) ![Python](https://img.shields.io/badge/Python-3776AB?style=flat-square&logo=python&logoColor=white) ![BGE-M3](https://img.shields.io/badge/BGE--M3-A2519C?style=flat-square) |
| **Infrastructure** | ![AWS](https://img.shields.io/badge/AWS-232F3E?style=flat-square&logo=amazonaws&logoColor=white) ![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white) ![Terraform](https://img.shields.io/badge/Terraform-7B42BC?style=flat-square&logo=terraform&logoColor=white) ![Amazon SQS](https://img.shields.io/badge/Amazon_SQS-FF4F8B?style=flat-square&logo=amazonsqs&logoColor=white) ![AWS Lambda](https://img.shields.io/badge/AWS_Lambda-FF9900?style=flat-square&logo=awslambda&logoColor=white) ![S3](https://img.shields.io/badge/S3-B8523E?style=flat-square&logo=amazons3&logoColor=white) ![CloudFront](https://img.shields.io/badge/CloudFront-D87723?style=flat-square&logo=amazonaws&logoColor=white) |
| **Monitoring** | ![Prometheus](https://img.shields.io/badge/Prometheus-E6522C?style=flat-square&logo=prometheus&logoColor=white) ![Grafana](https://img.shields.io/badge/Grafana-F46800?style=flat-square&logo=grafana&logoColor=white) ![Loki](https://img.shields.io/badge/Loki-49576C?style=flat-square&logo=grafana&logoColor=white) ![Grafana Alloy](https://img.shields.io/badge/Grafana_Alloy-F46800?style=flat-square&logo=grafana&logoColor=white) ![CloudWatch](https://img.shields.io/badge/CloudWatch-BF3F6E?style=flat-square&logo=amazoncloudwatch&logoColor=white) |
| **Development / Quality** | ![Gradle](https://img.shields.io/badge/Gradle-02303A?style=flat-square&logo=gradle&logoColor=white) ![JUnit 6](https://img.shields.io/badge/JUnit_6-25A162?style=flat-square&logo=junit5&logoColor=white) ![Testcontainers](https://img.shields.io/badge/Testcontainers-1783CC?style=flat-square&logo=testcontainers&logoColor=white) ![k6](https://img.shields.io/badge/k6-7D64EE?style=flat-square&logo=k6&logoColor=white) |
| **CI / CD** | ![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white) ![GHCR](https://img.shields.io/badge/GHCR-262E3A?style=flat-square&logo=github&logoColor=white) ![Dependabot](https://img.shields.io/badge/Dependabot-1F6FEB?style=flat-square&logo=dependabot&logoColor=white) |

운영 데이터는 RDS MySQL과 ElastiCache(Valkey), 배포는 EC2·ALB/WAF·CloudFront 등을 사용합니다. Swagger UI, S3Mock, Docker Compose 및 Spring Actuator/Micrometer를 개발·운영에 활용합니다.

<br>

## ERD

스키마는 Flyway 마이그레이션(`src/main/resources/db/migration`, V1~V96)으로 관리합니다. 핵심 흐름의 테이블만 간추렸고, 전체는 마이그레이션이 정본입니다.

<details open>
<summary><b>응모권 · 이벤트 · 추첨</b></summary>

```mermaid
erDiagram
    member ||--o| creator : "크리에이터 승격"
    creator ||--o{ mission : "운영"
    mission ||--o{ mission_completion : "완료"
    member ||--o{ mission_completion : "수행"
    mission_completion ||--o{ ticket_ledger : "EARN"
    member ||--o{ user_ticket_balance : "크리에이터별 잔액"
    creator ||--o{ user_ticket_balance : ""
    creator ||--o{ event : "개최"
    event ||--o{ event_prize : "상품"
    event ||--o{ event_entry : "응모"
    member ||--o{ event_entry : "응모자"
    event_entry ||--o{ ticket_ledger : "SPEND"
    event ||--o| draw_snapshot : "마감 Snapshot(이벤트당 1개)"
    draw_snapshot ||--o{ draw_snapshot_candidate : "후보"
    event ||--o{ drawing : "추첨"
    draw_snapshot ||--o{ drawing : "입력"
    draw_seed ||--o| drawing : "Seed(추첨당 1개)"
    drawing ||--o{ drawing : "재추첨(원본)"
    drawing ||--o{ winner : "당첨"
    member ||--o{ winner : ""
    drawing ||--o{ redraw_request : "재추첨 요청"
```

</details>

<details>
<summary><b>회원 · 크리에이터</b></summary>

```mermaid
erDiagram
    member ||--o{ oauth_account : "소셜 로그인"
    member ||--o{ creator_follow : "도킹"
    creator ||--o{ creator_follow : ""
    creator ||--|| creator_space : "Space"
    creator ||--o{ creator_post : "게시글"
    creator_post ||--o{ creator_post_comment : "댓글"
    creator ||--o{ creator_schedule : "일정"
    member ||--o{ member_interest : "관심 분야"
```

</details>

<br>

## API 요약

모든 외부 API는 `/api` 아래에 있습니다. 전체 목록은 [전체 API 인덱스](docs/api-index.md), 요청·응답 규약은 [공통 API 규약](docs/common/api.md)을 따릅니다.

<details>
<summary>도메인별 API 펼치기</summary>

| 도메인 | 주요 경로 | 내용 |
| --- | --- | --- |
| Creator Space | `/creators` 외 | 공개 Creator 목록, Space 조회, 프로필·slug 수정 ([Space API](docs/domains/creator/space-api.md)) |
| Mission | `/creators/{creatorId}/missions`, `.../{missionId}/complete` | 미션 조회, 완료(`requestId` 멱등) |
| Ticket | `/creators/{creatorId}/tickets`, `.../tickets/history` | 응모권 Balance·Ledger 조회 |
| Event · Entry | `/events`, `/events/{eventId}`, `/events/{eventId}/entries` | 이벤트 조회, 응모(`requestId` 멱등), 내 응모 |
| Creator 운영 | `/creator/events`, `/creator/events/{eventId}/approval-request` | 이벤트 생성·수정·삭제, 승인 요청 |
| 마감 · 추첨 | `/events/{eventId}/close`, `/admin/events/{eventId}/snapshot`, `/admin/events/{eventId}/drawings` | 마감 요청, Snapshot 조회, 추첨 실행·검증·공개, 재추첨 |
| Admin | `/admin/events`, `/admin/events/{eventId}/approve`, `/reject` | 이벤트 심사·운영, 이상 탐지 검토, Dead Stream replay |

</details>

<br>

## 프로젝트 구조

도메인 단위 패키지(`kr.co.cking`)로 나누고, 각 도메인은 `presentation` · `application` · `domain` · `repository` 계층을 따릅니다.

```text
kr.co.cking
├── common/         공통 응답·예외·설정, 이미지 정규화·저장소
├── auth/           OAuth2 로그인, Access JWT, Login Code
├── member/ creator/ follow/ interest/   회원, 크리에이터(추천 결과·행동 수집 포함), 팔로우, 관심 분야(추천 후보 포함)
├── post/ sanction/ upload/              게시글·댓글, 댓글 제재, 이미지 업로드
├── calendar/ notification/ recommendation/   일정, 알림, 추천 자격·공통 규칙
├── mission/ quiz/ subscriptionverification/   미션, AI 퀴즈, YouTube 구독 인증
├── ticket/ stream/ abuse/               응모권 Balance·Ledger, Redis Stream Consumer, 비정상 행동 탐지
├── event/ snapshot/ drawing/ winner/ redraw/   이벤트 마감, 추첨, 당첨, 재추첨
└── support/        마스킹 등 보조 기능
```

패키지별 책임과 코드 구조 원칙은 [작업 흐름과 코드 구조](docs/common/workflow-and-structure.md)를 봅니다.

<br>

## 실행 방법

JDK 21과 Docker Desktop이 필요합니다.

```bash
git clone https://github.com/URECA-Cking/Cking-BE.git
cd Cking-BE
git switch develop

docker compose up -d        # MySQL, Redis, S3Mock
export JWT_SECRET=$(openssl rand -base64 32)
./gradlew bootRun           # Windows: .\gradlew.bat bootRun
./gradlew test              # 테스트
```

소셜 로그인, AI 퀴즈, 구독 인증 등 선택 환경변수와 종료 방법은 [로컬 개발 가이드](docs/common/local-development.md)를 봅니다.

<br>

## 문서 모음

전체 목록은 [문서 인덱스](docs/README.md)에 있습니다. API 계약의 정본은 [전체 API 인덱스](docs/api-index.md)와 도메인별 API 문서이고, DB 구조의 정본은 `src/main/resources/db/migration/`입니다.

| 묶음 | 문서 |
| --- | --- |
| **공통** | [공통 API 규약](docs/common/api.md) · [이미지 검증·정규화](docs/common/image.md) · [로컬 개발 가이드](docs/common/local-development.md) · [작업 흐름과 코드 구조](docs/common/workflow-and-structure.md) |
| **응모권·이벤트** | [Ticket](docs/domains/ticket/README.md) · [Stream](docs/domains/stream/README.md) · [Event](docs/domains/event/README.md) · [Mission](docs/domains/mission/README.md) |
| **추첨** | [Snapshot](docs/domains/snapshot/README.md) · [Drawing](docs/domains/drawing/README.md) · [Redraw](docs/domains/redraw/README.md) · [Winner](docs/domains/winner/README.md) |
| **AI 기능** | [추천](docs/domains/creator/similarity-recommendation.md) · [댓글](docs/domains/post/README.md) · [구독 인증](docs/domains/subscription-verification/README.md) · [AI Quiz](docs/domains/quiz/README.md) · [이상 탐지](docs/domains/abuse-detection/README.md) |
| **인증** | [Auth](docs/domains/auth/README.md) · [Auth API](docs/domains/auth/api.md) |
| **운영** | [부하 테스트](docs/operations/loadtest.md) · [롤링 배포와 마이그레이션](docs/operations/rolling-deploy.md) · [CI 테스트 시간 개선](docs/operations/ci-test-time.md) |

<br>

## 저장소 안내

| Repository | 내용 |
| --- | --- |
| [**Cking-BE**](https://github.com/URECA-Cking/Cking-BE) | 도메인, 인증, 응모권, 이벤트 마감, Snapshot, 추첨, AI 연동 |
| [**Cking-FE**](https://github.com/URECA-Cking/Cking-FE) | 팬·크리에이터·관리자 웹/PWA |
| [**Cking-Infra**](https://github.com/URECA-Cking/Cking-Infra) | AWS, Terraform, CI/CD, 모니터링, 운영 인프라 |
| [**Cking-LLM-Benchmark**](https://github.com/URECA-Cking/Cking-LLM-Benchmark) | 크리에이터 추천 모델·방식 평가 |
| [**Cking-VLM-Benchmark**](https://github.com/URECA-Cking/Cking-VLM-Benchmark) | YouTube 구독 화면 VLM 비교 |
| [**Cking-Quiz-Benchmark**](https://github.com/URECA-Cking/Cking-Quiz-Benchmark) | 영상 Grounding·퀴즈 생성 및 평가 |
| [**Cking-Filtering-Benchmark**](https://github.com/URECA-Cking/Cking-Filtering-Benchmark) | 댓글 필터링 방식·정책 평가 |

<br>

## 팀원

| 이름 | 담당 영역 | 핵심 기여 |
|:---:|---|---|
| [권혁준](https://github.com/hyuckjoon9) (팀장) | 인증·인가, 운영 백오피스, 이상 행동 탐지, AI 구독 인증 미션 | OAuth2/JWT 인증과 Creator·Event 심사·운영 기능, Redis Lua 기반 이상 행동 탐지와 구독 인증 VLM 벤치마크 |
| [김태연](https://github.com/taeyeonon) | 미션 도메인, AI 퀴즈 미션, 리워드 시스템 | Gemini Grounding·GPT Judge 기반 퀴즈 생성·품질 평가 파이프라인, 퀴즈 수정·게시·응시·채점과 Redis 응모권 보상 연동 |
| [이성집](https://github.com/rien00) | 이벤트 응모 프로세스, 데이터 정합성, AI 맞춤형 추천 | Redis Streams 기반 응모권 영속화와 Gate·Cutoff·Drain 마감 처리, 잔액 정합성 복구와 임베딩 기반 크리에이터 추천 API |
| [장근창](https://github.com/rmsckd1640) | 인프라·배포, 관측·장애 대응, 이미지 업로드 파이프라인, 응모 경로 안정화 | AWS 인프라 구축(Terraform)과 배포 자동화, 관측·경보·장애 대응 체계와 부하·장애 주입 검증, S3·SQS·Lambda 이미지 처리 파이프라인, 응모 Redis·Stream 결함 수정과 처리량 개선 |
| [정문구](https://github.com/Jmg9808) | 미션 도메인, 공용 리워드, 크리에이터 스페이스 | 출석·좋아요 미션 검증과 Redis Lua·Stream 기반 공용 응모권 발급, Creator 일정·개인 캘린더 API와 소유권·시간대 검증 |
| [정윤희](https://github.com/uniofficial) | 이벤트 마감·추첨·당첨 운영 시스템, 인증·인가, 이상 행동 탐지, AI 구독 인증 미션 | OAuth2/JWT 인증과 Snapshot·재현 검증·재추첨·당첨 결과 공개 흐름, Redis Lua 기반 이상 행동 탐지와 Gemini VLM 구독 인증·보상 |
| [정자비](https://github.com/mercy0704) | 응모권 적립 시스템, AI 댓글 필터링, 콘텐츠 모더레이션 | Redis Lua 기반 응모권 적립·차감 원자 처리와 멱등성·중복 방지, Creator Space·커뮤니티·신고·제재 기능과 AI 댓글 필터링·비동기 판정 연동 |
| [조성원](https://github.com/ch0rca) | 추첨 알고리즘, AI 맞춤형 추천, 데이터 파이프라인 | Seed 기반 가중 추첨 엔진과 재현성·성능 검증·실패 복구, AI 크리에이터 추천·콘텐츠 태깅과 배치 자동화·API 연동 |
