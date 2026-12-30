# 로컬 개발 가이드

로컬 실행, 환경변수, 테스트, Docker 종료를 안내합니다. 프로젝트 소개는 [README](../../README.md), 브랜치·PR 흐름과 코드 구조는 [작업 흐름과 코드 구조](workflow-and-structure.md)를 봅니다.

## 목차

* [기술 스택](#기술-스택)
* [1. 사전 준비](#1-사전-준비)
* [2. 처음 프로젝트를 받는 경우](#2-처음-프로젝트를-받는-경우)
* [3. 이미 프로젝트를 받은 경우](#3-이미-프로젝트를-받은-경우)
* [4. Docker 실행](#4-docker-실행)
* [5. 애플리케이션 실행](#5-애플리케이션-실행)
* [6. 테스트 실행](#6-테스트-실행)
* [7. Docker 종료](#7-docker-종료)

---

## 기술 스택

* Java 21
* Spring Boot 4.1.1
* Gradle
* MySQL 8.4
* Redis 7.2
* Flyway
* Docker Compose

---

# 1. 사전 준비

로컬 실행 전에 아래 프로그램이 필요합니다.

* Git
* JDK 21
* Docker Desktop

설치 확인:

### Windows

```powershell
git --version
java -version
docker --version
docker compose version
```

### macOS

```bash
git --version
java -version
docker --version
docker compose version
```

Java 버전은 **21**이어야 합니다.

---

# 2. 처음 프로젝트를 받는 경우

## Windows

```powershell
git clone https://github.com/URECA-Cking/Cking-BE.git
cd Cking-BE

git switch develop

docker compose up -d

$env:JWT_SECRET="..."   # 생성 방법은 5절 참고
.\gradlew.bat bootRun
```

## macOS

```bash
git clone https://github.com/URECA-Cking/Cking-BE.git
cd Cking-BE

git switch develop

docker compose up -d

export JWT_SECRET=...   # openssl rand -base64 32, 5절 참고
./gradlew bootRun
```

Docker Compose 실행 시 아래 환경이 자동으로 생성됩니다.

| 항목         | 값         |
| ---------- | --------- |
| MySQL Host | localhost |
| MySQL Port | 3306      |
| Database   | cking     |
| Username   | cking     |
| Password   | cking     |
| Redis Host | localhost |
| Redis Port | 6379      |
| S3Mock (이미지 저장소) | http://localhost:9090 |
| S3 버킷    | cking-local-uploads |

별도의 MySQL Database 생성이나 Redis·버킷 설정은 필요하지 않습니다.
로컬에서 올린 이미지는 S3Mock에 저장되고, 게시글 등의 이미지 주소도 `http://localhost:9090/...`으로 나옵니다.

---

# 3. 이미 프로젝트를 받은 경우

작업 시작 전에 최신 `develop`을 반영합니다.

```bash
git switch develop
git pull origin develop
```

`docker-compose.yml`이 바뀌었으면 새 컨테이너가 뜨도록 한 번 더 실행합니다.

```bash
docker compose up -d
```

이후 작업 브랜치를 생성합니다.

```bash
git switch -c feat/이슈번호-작업내용
```

예:

```bash
git switch -c feat/12-event-create
```

작업 목적에 맞는 브랜치 이름을 사용합니다.

---

# 4. Docker 실행

MySQL, Redis, S3Mock(이미지 저장소)을 실행합니다.

### Windows / macOS 공통

```bash
docker compose up -d
```

실행 상태 확인:

```bash
docker compose ps
```

또는:

```bash
docker ps
```

정상적으로 실행되면 다음 컨테이너가 표시됩니다.

```text
cking-mysql
cking-redis
cking-s3mock
```

MySQL은 `3306`, Redis는 `6379`, S3Mock은 `9090` 포트를 사용합니다.

이미 다른 프로그램이나 Docker Container가 해당 포트를 사용 중이면 실행에 실패할 수 있습니다.

---

# 5. 애플리케이션 실행

`JWT_SECRET`은 `openssl rand -base64 32`로 생성합니다. 시크릿 값은 저장소, 로그, Issue, PR에 남기지 않습니다.

## Windows

```powershell
$env:JWT_SECRET="..."

# 소셜 로그인을 사용할 때만
$env:SPRING_PROFILES_ACTIVE="local,oauth"
$env:OAUTH_GOOGLE_CLIENT_ID="..."
$env:OAUTH_GOOGLE_CLIENT_SECRET="..."
$env:OAUTH_KAKAO_CLIENT_ID="..."
$env:OAUTH_KAKAO_CLIENT_SECRET="..."

# AI 퀴즈 생성을 사용할 때만
$env:QUIZ_GENERATION_ENABLED="true"
$env:GEMINI_API_KEY="..."

# 구독 인증 제출을 켤 때만
$env:SUBSCRIPTION_VERIFICATION_SUBMISSION_ENABLED="true"
$env:SUBSCRIPTION_GEMINI_API_KEY="..."

.\gradlew.bat bootRun
```

## macOS

```bash
export JWT_SECRET=...

# 소셜 로그인을 사용할 때만
export SPRING_PROFILES_ACTIVE=local,oauth
export OAUTH_GOOGLE_CLIENT_ID=...
export OAUTH_GOOGLE_CLIENT_SECRET=...
export OAUTH_KAKAO_CLIENT_ID=...
export OAUTH_KAKAO_CLIENT_SECRET=...

# AI 퀴즈 생성을 사용할 때만
export QUIZ_GENERATION_ENABLED=true
export GEMINI_API_KEY=...

# 구독 인증 제출을 켤 때만
export SUBSCRIPTION_VERIFICATION_SUBMISSION_ENABLED=true
export SUBSCRIPTION_GEMINI_API_KEY=...

./gradlew bootRun
```

AI 퀴즈 생성은 `QUIZ_GENERATION_ENABLED`가 기본값 `false`라 꺼져 있고, 꺼진 상태에서 호출하면 503 `QUIZ_GENERATION_DISABLED`로 실패합니다. `QUIZ_GENERATION_ENABLED=true`로 켠 뒤 `GEMINI_API_KEY`가 없으면 애플리케이션은 기동되지만 생성 호출은 Provider 오류로 실패합니다. Gemini 설정은 `GEMINI_MODEL`, `GEMINI_BASE_URL`, `GEMINI_CONNECT_TIMEOUT`, `GEMINI_READ_TIMEOUT`, `GEMINI_MAX_ATTEMPTS`로 바꿀 수 있습니다. 타임아웃은 ISO-8601 Duration 형식(예: `PT30S`)이고, `GEMINI_MAX_ATTEMPTS`는 최초 호출을 포함한 최대 시도 횟수입니다. HTTP 429·5xx만 재시도하며 타임아웃은 재시도하지 않습니다.

AI 퀴즈용 YouTube 영상 Grounding은 같은 `GEMINI_API_KEY`를 쓰고, 나머지 설정은 `QUIZ_GROUNDING_MODEL`, `QUIZ_GROUNDING_BASE_URL`, `QUIZ_GROUNDING_CONNECT_TIMEOUT`, `QUIZ_GROUNDING_READ_TIMEOUT`, `QUIZ_GROUNDING_MAX_ATTEMPTS`(기본 3), `QUIZ_GROUNDING_RETRY_BACKOFF`, `QUIZ_GROUNDING_RETRY_BACKOFF_MAX`, `QUIZ_GROUNDING_MAX_OUTPUT_TOKENS`로 따로 둡니다. 계약은 [AI Quiz README](../domains/quiz/README.md#영상-grounding-이슈-524)를 따릅니다.

구독 인증 제출 기능과 `SUBSCRIPTION_GEMINI_*` 설정은 [구독 인증 README](../domains/subscription-verification/README.md)를 따릅니다.

실행을 종료하려면:

```text
Ctrl + C
```

---

# 6. 테스트 실행

MySQL과 Redis Container가 실행 중이어야 합니다.

## Windows

```powershell
.\gradlew.bat test
```

## macOS

```bash
./gradlew test
```

테스트 태스크는 `src/test/resources/application-test.yml`을 추가로 읽어 HikariCP의 최대 연결 수를 3으로 제한합니다. 이 설정은 테스트 실행에만 적용되며, 로컬·개발·운영 애플리케이션의 연결 풀 설정에는 영향을 주지 않습니다.

---

# 7. Docker 종료

Container만 종료:

```bash
docker compose down
```

DB 데이터까지 완전히 삭제:

```bash
docker compose down -v
```

> `-v`를 사용하면 로컬 MySQL 데이터와 S3Mock에 저장된 업로드 이미지가 모두 삭제됩니다.


작업 흐름과 코드 구조는 [작업 흐름과 코드 구조](workflow-and-structure.md)를 봅니다.
