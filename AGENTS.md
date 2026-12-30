# 작업 규칙

- 기본으로 `README.md`와 `docs/README.md`만 읽는다.
- 작업 범위에 관련된 문서·코드·마이그레이션만 추가로 읽는다.
- API 계약의 정본은 `docs/api-index.md`와 해당 도메인 API 문서다.
- 외부 REST API를 추가·수정하기 전에는 `docs/common/api.md`를 반드시 읽고 따른다.
- 인증 도입 전 사용자 식별 규약(`userId`의 위치·타입)은 `docs/common/api.md`를 정본으로 한다.
- OAuth2·Spring Security·JWT·인증·인가 작업 전에는 `docs/domains/auth/README.md`, `docs/domains/auth/api.md`, `docs/common/api.md`를 반드시 읽는다. 인증 설계와 외부 API 목표 계약의 정본은 각각 Auth README와 Auth API다. Application/Domain은 Spring Security·OAuth·JWT에 직접 의존하지 않으며, 호출자 Request `userId`와 업무 데이터 `userId`/`memberId`를 구분해 인증 도입만으로 내부 업무 식별자를 삭제하지 않는다.
- DB 구조의 정본은 `src/main/resources/db/migration/`이다.
- 공통 오류는 `common`, 업무 오류는 각 도메인 `ErrorCode` enum에 둔다.
- 다른 도메인의 Entity·Repository로 상태를 직접 변경하지 않는다.
- Event 상태 변경은 `EventCommandService`만 사용한다.
- 문서는 원칙적으로 300줄 이하로 유지하고, 초과하면 관심사별로 분리한다. 루트 `README.md`는 이 제한에서 제외한다.
- API·DB·상태 전이·외부 동작을 바꾸면 관련 정본 문서도 함께 갱신한다.
- 이 저장소는 포트폴리오와 실험을 위한 개인 Fork다. 원본 조직 저장소와 기존 개발·운영 인프라는 변경하지 않는다. 배포 스크립트나 운영 설정을 실제 환경에 실행·적용하지 않는다.
- 커밋, push, Issue·PR 생성은 사용자의 명시적 요청이 있을 때만 수행한다. 원격 작업 전 대상이 개인 Fork인지 확인한다.
- Issue·PR 생성 전 개인 저장소의 템플릿과 필수 항목을 확인하고, 생성 후 제목·라벨·본문이 양식과 일치하는지 검증한다. 적용할 템플릿이 없거나 사용할 수 없으면 사용자에게 알린다.

## 테스트

- 기능 구현 또는 버그 수정 시 변경된 동작을 검증하는 테스트를 추가한다.
- 기존 테스트로 충분히 검증되는 경우 불필요한 테스트를 추가하지 않는다.
- 구현 완료 후 관련 테스트를 실행한다.
- 단순 문서, 설정, 리팩터링 등 동작 변화가 없는 변경에는 테스트 추가를 강제하지 않는다.

## Git 및 협업 규칙

- 커밋 형식: `type: 변경 내용`. `type` 뒤에 범위를 붙이지 않는다.
- `type`은 `feat`, `fix`, `refactor`, `docs`, `test`, `ci`, `chore` 중 변경 목적에 맞는 값을 쓴다.
- 커밋 제목은 한국어로 간결하게 쓰고, 콜론 뒤에 공백 한 칸을 둔다. 제목 끝에 마침표를 붙이지 않는다. 예: `feat: 이벤트 생성 기능 추가`
- 서로 다른 목적의 변경은 가능한 한 별도 커밋으로 나눈다.
- 이슈 라벨, 작업 브랜치 접두사, 커밋 `type`, PR 제목에는 같은 작업 유형을 쓴다.
- 이슈가 있는 작업 브랜치는 `type/이슈번호-간단한-내용` 형식으로 만든다. 예: `fix/12-redis-reconnect`. 이슈가 없는 작업은 `type/간단한-내용` 형식으로 만든다.
- 이슈 제목은 `[TYPE] 제목` 형식으로 쓴다. 유형은 대문자로 쓰고 이슈 번호는 제목에 넣지 않는다. 예: `[FEAT] 이벤트 생성 API 추가`.
- 버그는 `.github/ISSUE_TEMPLATE/fix.md`, 그 밖의 작업은 `.github/ISSUE_TEMPLATE/feature.md`를 쓴다. 버그가 아니면 제목 접두사와 라벨을 실제 유형에 맞게 바꾼다.
- PR 제목은 이슈 제목과 같은 `[TYPE] 설명` 형식으로 쓴다. 유형은 대문자로 쓰고 대괄호 뒤에 공백을 한 칸 둔다. 콜론은 붙이지 않는다. 예: `[DOCS] README를 프로젝트 소개 중심으로 개편`. 대상 브랜치는 `develop`이다.
- 이슈와 PR 본문은 `.github/`의 양식을 작업 내용에 맞게 채운다. 해당하지 않는 선택 절은 삭제한다.
