# CLAUDE.md

HIARC-Platform-BE 프로젝트의 Claude Code 가이드입니다.

---

## Overview

### About

홍익대학교 컴퓨터공학과 알고리즘 학회 **HI-ARC**의 플랫폼 백엔드 서버입니다.

- **회원/학회원 관리**: solved.ac OAuth2 로그인 + 홍익대 이메일 인증, 학회 가입 신청 및 승인, 학기별 학회원 관리.
  회원은 `member_v3` 이고, 전환 전 회원(`member`)은 지난 기록 표시용으로만 읽습니다
- **스터디**: 스터디 개설/모집, 강의(회차)·과제·출석 관리, 과제 링크 등록과 강사의 수동 완료 체크
- **레이팅**: 시즌·이벤트 기반 랭킹, 스트릭. 15분마다 현재 학기 학회원을 큐에 넣고 solved.ac API 로 티어와 새 풀이를 반영합니다(`rating_v3`).
  전환 전 기록(`rating_v2`)은 남아 있지만 더 이상 읽거나 쓰지 않습니다
- **공지/수상/일정**: 공지사항, 수상 기록, 학회 일정 관리
- **리크루팅**: 학기별 모집 공고 및 지원 흐름

### Tech Stack

- Java 25 + Spring Boot 4.0.x + Gradle 9 (단일 모듈)
- PostgreSQL (Supabase 호스팅) + Spring Data JPA(Hibernate 7) + QueryDSL 5.1
- Flyway (스키마 마이그레이션 — dev/prod 모두 `ddl-auto: validate`, [db/migration/README.md](./src/main/resources/db/migration/README.md))
- Spring Modulith 2.0 (이벤트 레지스트리 전용 — 크로스 도메인 쓰기 전파, [EVENT.md](./.claude/EVENT.md))
- Redis (Refresh Token · 이메일 인증 코드 저장, 둘 다 TTL 기반)
- Spring Security 7 + **solved.ac OAuth2** 로그인(인가 코드 + PKCE S256, OIDC 아님) + JWT (쿠키 기반, jjwt 0.13 + gson)
- spring-boot-starter-mail (홍익대 이메일 인증 코드 발송, SMTP 동기 발송)
- AWS SDK v2: **S3 전용** (presigned URL). Lambda 연동은 전면 회수됐다
- **RestClient + HTTP Interface**(`@HttpExchange` · `@ImportHttpServices`, `spring-boot-restclient`) —
  LinearSolve 파트너 API와 solved.ac API v4 두 곳에만 쓴다. Feign/WebClient 는 쓰지 않는다
  ([EXTERNAL.md](./.claude/EXTERNAL.md) 6·7절)
- springdoc-openapi 3 (Swagger), OpenCSV (CSV 내보내기)
- **JSON 바인딩은 Jackson 3(`tools.jackson.*`)** — Boot 4 기본값. 단 애너테이션은
  Jackson 3 에서도 `com.fasterxml.jackson.annotation.*` 를 그대로 쓴다

> **주의**: README.md의 "MySQL", "Elastic Beanstalk" 표기는 낡은 정보입니다. 실제는 Supabase PostgreSQL + EC2(t4g.small) Docker 배포입니다.

---

## Build & Verify

```bash
# 전체 빌드 (테스트 포함)
./gradlew clean build

# 코드 포맷팅 (Spotless, palantirJavaFormat)
./gradlew spotlessApply

# 포맷 검증만
./gradlew spotlessCheck

# 테스트 실행
./gradlew test
```

- QueryDSL Q클래스는 `src/main/generated`에 생성되며 `clean` 시 삭제됩니다.
- **스키마를 바꾸는 엔티티 변경은 `src/main/resources/db/migration/`에 마이그레이션을 함께 추가**해야 합니다.
  dev/prod가 `ddl-auto: validate`라 빠뜨리면 배포 시 기동이 실패합니다. 테스트는 H2 `create-drop`이라
  잡아주지 못하니 작성 규칙과 검증 절차는 [db/migration/README.md](./src/main/resources/db/migration/README.md)를 따르세요.
  한 번 적용된 마이그레이션 파일은 절대 수정하지 말고 새 버전을 추가합니다.
- `compileJava` 시 `updateGitHooks` 태스크가 `scripts/pre-commit`을 git 훅 디렉터리(`git rev-parse --git-path hooks`. 보통 `.git/hooks`, git worktree 에서는 메인 저장소의 `.git/hooks`)에 자동 설치합니다. git 저장소가 아니면 건너뜁니다. 이 훅은 커밋 전에 `spotlessApply`를 실행하고 변경된 파일을 다시 스테이징합니다.
- 로컬 기본 프로필은 `local`이며, 이때 Spring Security는 전부 permitAll입니다 (`LocalWebSecurityConfig`).

---

## Git Convention

### Branch Naming

```
{type}/{issue-number}-{description}
```

**타입** (PR 자동 채움 워크플로의 정규식 기준):
`feat` | `feature` | `fix` | `docs` | `refactor` | `chore` | `test` | `style` | `perf` | `build` | `ci`

**예시**:
```
feature/132-claude-docs-setup
fix/120-rating-count-query
```

- 기본 브랜치는 `develop`(개발 서버 배포), `main`은 운영 배포용입니다.

### Commit / PR Message

- `type: 한국어 설명` 형식 (예: `feat: 스터디 출석 체크 API 구현`)
- PR은 **Squash and Merge**로 병합되며 PR 제목이 커밋 메시지가 됩니다.
- PR 제목/본문은 `pull_request_auto_fill.yml` 워크플로가 브랜치명과 연결 이슈로부터 자동 생성합니다. PR 템플릿의 `{github-issue-placeholder-do-not-modify}` 토큰을 수정하지 마세요 — `close #이슈번호`로 자동 치환됩니다.

### Release (운영 배포)

- develop → main 릴리스 PR: 제목은 버전(`vX.Y.Z`), **Create a merge commit**으로 병합합니다. 일반 PR의 Squash와 다릅니다 — 릴리스 PR을 Squash하면 main이 develop과 영구 분기합니다.
- 병합 후 GitHub Release 발행(태그 `vX.Y.Z`, **target `main`**, Generate release notes) → 태그 push가 운영 배포를 트리거합니다. main push 자체는 아무것도 배포하지 않습니다.
- git 태그가 버전의 SSOT입니다 — `build.gradle`의 `version`은 bump하지 않습니다. 상세 절차·핫픽스·롤백은 [DEPLOYMENT.md](./.claude/DEPLOYMENT.md)를 따르세요.

---

## Related Docs

- **항상** 수행하려는 작업과 관련된 문서를 아래에서 확인하세요.

### Architecture & Convention

| 문서 | 설명 |
|------|------|
| [DOMAIN.md](./.claude/DOMAIN.md) | 도메인 아키텍처, 계층별 코딩 컨벤션 |
| [EVENT.md](./.claude/EVENT.md) | 도메인 이벤트 전략, Modulith 레지스트리, 핸들러 멱등 규칙 |
| [EXCEPTION.md](./.claude/EXCEPTION.md) | 예외 처리 전략, API 응답 규격 |
| [TESTING.md](./.claude/TESTING.md) | 테스트 현황 및 작성 가이드 |

### Auth & Security

| 문서 | 설명 |
|------|------|
| [SECURITY.md](./.claude/SECURITY.md) | OAuth2 로그인, JWT 쿠키 인증, 역할 체계, 가입/승인 흐름 |

### Batch & External

| 문서 | 설명 |
|------|------|
| [SCHEDULER.md](./.claude/SCHEDULER.md) | 스케줄러 (레이팅 갱신 큐, 학기 롤오버), 비동기 처리 |
| [EXTERNAL.md](./.claude/EXTERNAL.md) | 외부 연동 (LinearSolve 파트너 API, solved.ac API v4, AWS S3) |
| [LOGGING.md](./.claude/LOGGING.md) | 로깅 체계 (프로필별 레벨, 요청 로깅, 레벨 규율), CloudWatch Logs 연동 |

### Infra & Deploy

| 문서 | 설명 |
|------|------|
| [INFRASTRUCTURE.md](./.claude/INFRASTRUCTURE.md) | 인프라 구성, 프로필/설정 파일 구조 |
| [DEPLOYMENT.md](./.claude/DEPLOYMENT.md) | CI/CD 파이프라인, PR 자동화 |
