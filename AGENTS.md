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
- 커밋 메시지는 한국어로 작성한다. 예: `feat: 이벤트 생성 기능 추가`

## 테스트

- 기능 구현 또는 버그 수정 시 변경된 동작을 검증하는 테스트를 추가한다.
- 기존 테스트로 충분히 검증되는 경우 불필요한 테스트를 추가하지 않는다.
- 구현 완료 후 관련 테스트를 실행한다.
- 단순 문서, 설정, 리팩터링 등 동작 변화가 없는 변경에는 테스트 추가를 강제하지 않는다.
