# INFRASTRUCTURE.md

이 문서는 HIARC-Platform-BE 프로젝트의 배포 인프라와 설정 파일 구조를 설명합니다.

## 아키텍처 개요

```
GitHub Actions (arm64 이미지 빌드)
        │ push
   Docker Hub ──pull──▶ EC2 t4g.small (ARM Graviton)
                          ├── dev  (docker compose -p dev,  server:8081, redis:6380, 프로필 test)
                          └── prod (docker compose -p prod, server:8080, redis:6379, 프로필 prod)
                                │
                                └──▶ Supabase PostgreSQL (외부 관리형 DB)
```

- **서버**: EC2 t4g.small 1대에 dev/prod 컴포즈 프로젝트 분리 배치. 이미지는 `linux/arm64`로 빌드됩니다 (Graviton 대응 — CI 워크플로의 platforms 참고).
- **DB**: Supabase 호스팅 PostgreSQL (`aws-1-ap-northeast-2` pooler). 서버 EC2와 별개 인프라입니다.
- **Redis**: 각 컴포즈에 `redis:alpine` 컨테이너. 용도는 **Refresh Token + 이메일 인증 코드** 저장이며 `@Cacheable` 캐싱은 없습니다. 두 용도 모두 TTL 기반이라 별도 정리 스케줄러가 없습니다.

`docker-compose.dev.yml` 예시:

```yaml
services:
  server:
    image: ${IMAGE_REFERENCE}
    ports: ["8081:8080"]
    env_file: [.env]
    environment:
      - TZ=Asia/Seoul
      - SPRING_PROFILES_ACTIVE=test   # dev 서버는 'test' 프로필로 구동
  redis:
    image: redis:alpine
    ports: ["6380:6379"]
```

`Dockerfile`: `amazoncorretto:25` 베이스, `build/libs/*.jar` 복사, `TZ=Asia/Seoul`.

## Spring 프로필 구조

`application.yml`:

```yaml
spring:
  profiles:
    active: local          # 기본값
    group:
      test: test, datasource
      prod: prod, datasource
    include: [security, aws, modulith, mail, linearsolve, solvedac, rating]   # 모든 환경에서 항상 포함
  jpa:
    open-in-view: false
```

| 프로필 | 용도 | 특징 |
|--------|------|------|
| `local` (기본) | 로컬 개발 | 전용 yml 없음. `datasource` 그룹 미포함 → 별도 설정이 없으면 인메모리 H2로 폴백(Flyway는 off). `LocalWebSecurityConfig`로 **전부 permitAll** |
| `test` | **dev 서버** (주의: 테스트 코드용이 아님) | `ddl-auto: validate`, 쿠키명 `test-access`/`test-refresh`, Swagger 활성 |
| `prod` | 운영 서버 | `ddl-auto: validate`, 쿠키명 `access`/`refresh`, **Swagger 비활성** |
| `security` | (항상 포함) | solved.ac 로그인 registration, `jwt.*`, `cookie.domain`, `hiarc.official-account.*`, `forward-headers-strategy: framework` |
| `aws` | (항상 포함) | S3 버킷 |
| `modulith` | (항상 포함) | 이벤트 레지스트리 설정 |
| `mail` | (항상 포함) | SMTP 접속 정보, 이메일 인증 정책값(`email-verification.*`) |
| `linearsolve` | (항상 포함) | 파트너 API 자격증명(`client_credentials`, provider 는 `LINEARSOLVE_OIDC_ISSUER_URI` discovery), `spring.http.serviceclient.*`, 호출 제약(`linearsolve.partner.*`) |
| `solvedac` | (항상 포함) | solved.ac API v4 클라이언트 자격 증명(`solvedac.client-id`·`client-secret`), 요청 예산(`solvedac.rate-limit.*`), `spring.http.serviceclient.solvedac.*` |
| `datasource` | (test/prod 그룹) | PostgreSQL(`POSTGRESQL_*` env), Redis host `redis`, **Flyway 설정** |

### 스키마 관리 (Flyway)

스키마는 **Flyway가 소유**한다. dev·prod 모두 `ddl-auto: validate`라 마이그레이션을 빠뜨리면
기동 시점에 검증 실패로 드러난다. 마이그레이션은 `src/main/resources/db/migration/`에 있고,
작성·검증 규칙은 같은 디렉터리의 [`README.md`](../src/main/resources/db/migration/README.md)를 따른다.

| 환경 | 스키마 생성 주체 |
|---|---|
| 운영 / dev 서버 | Flyway (기동 시 자동 적용). 기존 DB는 `baseline-on-migrate`로 `V1`을 건너뛴다 |
| 테스트 | Hibernate `create-drop` (H2). **Flyway 비활성** — 마이그레이션 SQL은 CI에서 검증되지 않는다 |
| `local` | Hibernate (H2 폴백). **Flyway 비활성** — `application.yml`에서 기본 off, `datasource` 프로필에서만 on |

- 한 번 적용된 마이그레이션 파일은 **절대 수정하지 않는다**(`validate-on-migrate`가 체크섬을 검사).
- 롤백 워크플로가 없어 DB는 되돌아가지 않으므로 **additive 변경만** 넣는다.
- Flyway는 세션 수준 advisory lock을 쓴다. Supabase transaction mode 풀러(6543)로는 실패할 수 있으니
  `POSTGRESQL_PORT`가 세션 풀러/직접 연결(5432)인지 확인할 것.

### 설정 파일 목록 (`src/main/resources/`)

- `application.yml` — 프로필 그룹, 멀티파트 25MB, OSIV off
- `application-security.yml` — solved.ac 로그인/JWT/쿠키/공식 계정
- `application-mail.yml` — SMTP + 이메일 인증 정책 (TTL·쿨다운·상한·허용 도메인)
- `application-datasource.yml` — PostgreSQL + Redis (구 H2 설정은 주석 처리됨)
- `application-prod.yml` / `application-test.yml` — 환경별 오버라이드
- `application-aws.yml` — S3
- `application-linearsolve.yml` — LinearSolve 파트너 API (자격증명·base URL·타임아웃·호출 제약)
- `application-solvedac.yml` — solved.ac API v4 (클라이언트 자격 증명·base URL·타임아웃·요청 예산)
- `application-modulith.yml` — 이벤트 레지스트리
- `application-rating.yml` — 레이팅 갱신 큐 (적재 주기·워커 틱·피드 페이지·반영 하한)

### 환경 변수

모든 시크릿은 yml에서 `${ENV_VAR}` 참조로 주입되며, EC2에서는 컴포즈의 `env_file: .env`로 공급됩니다.

기존: `POSTGRESQL_HOST/PORT/DATABASE/USER/PASSWORD`, `JWT_SECRET_KEY`, `COOKIE_DOMAIN`, `S3_BUCKET_NAME`.
(`GOOGLE_OAUTH2_CLIENT_ID/SECRET`은 Google 로그인 제거와 함께, `LAMBDA_*_NAME`·`BOJ_USERNAME/PASSWORD`는
Lambda·BOJ 연동 회수와 함께, `HIARC_WEB_BASE_URL`은 공지 동기화 제거(#192)와 함께 **더 이상 사용하지 않습니다**.
배포 환경에서 제거하는 절차는 `docs/linearsolve-scoreboard/OPERATIONS.md` 참고.)

solved.ac 로그인(#196)으로 바뀐 변수:

| 변수 | 기본값 | 설명 |
|---|---|---|
| `HIARC_OFFICIAL_SOLVEDAC_USER_ID` | (빈 값) | 학기 롤오버 강등과 needSignup 판정에서 제외할 공식 계정의 **solved.ac 계정 번호**(숫자). 비우면 공식 계정이 없는 것으로 보고 기동은 막지 않는다. `HIARC_OFFICIAL_LINEARSOLVE_HANDLE` 을 대체한다 |
| `SOLVEDAC_CLIENT_ID` / `SOLVEDAC_CLIENT_SECRET` | `default` | 로그인 registration 의 client_id/secret. 아래 solved.ac API 클라이언트와 **같은 값**을 쓴다. 콘솔에 redirect_uri `{API 서버 주소}/login/oauth2/code/solvedac` 를 등록해야 한다 |

`LINEARSOLVE_OIDC_CLIENT_ID`/`LINEARSOLVE_OIDC_CLIENT_SECRET` 은 더 이상 쓰지 않습니다(로그인 registration 이 사라졌습니다).
JWT 서명 키 `JWT_SECRET_KEY` 는 전환 전과 같은 값을 그대로 씁니다. 전환 전 토큰은 키가 아니라 클레임으로 거릅니다([SECURITY.md](SECURITY.md) JWT 절).
`LINEARSOLVE_OIDC_ISSUER_URI` 는 **아직 필요합니다** — 레이팅 파트너 provider 가 이 issuer 의 discovery 로 토큰 엔드포인트를 찾습니다.
레이팅은 solved.ac 로 옮겨 갔지만 LinearSolve 파트너 연동은 되돌릴 일에 대비해 남아 있어, LinearSolve 잔여 제거(#198)에서 함께 걷어냅니다.

메일 인증 변수:

| 변수 | 기본값 | 설명 |
|---|---|---|
| `MAIL_SMTP_HOST` | (빈 값) | SMTP 호스트 |
| `MAIL_SMTP_PORT` | `587` | SMTP 포트 |
| `MAIL_SMTP_USERNAME` / `MAIL_SMTP_PASSWORD` | (빈 값) | SMTP 자격증명 |
| `MAIL_FROM` | (빈 값) | 발신자 주소. 비우면 SMTP 기본 발신자 사용 |

파트너 API 연동으로 추가된 변수 (전부 비어 있어도 컨텍스트는 기동하며, 실제 호출 시점에만 실패):

| 변수 | 기본값 | 설명 |
|---|---|---|
| `LINEARSOLVE_PARTNER_CLIENT_ID` | `default` | 파트너 앱 client_id |
| `LINEARSOLVE_PARTNER_CLIENT_SECRET` | `default` | 파트너 앱 client_secret. 발급·교체 시 **1회만 노출**되므로 수령 즉시 보관 |
| `LINEARSOLVE_PARTNER_BASE_URL` | (빈 값) | `https://<host>/api/partner/v1/` 형태. 비면 호출이 실패. 끝 슬래시는 있어도 없어도 되지만(Spring이 정규화), **각 엔드포인트 경로는 반드시 `/`로 끝나야** 합니다 — [EXTERNAL.md](EXTERNAL.md) 규약 참고 |

solved.ac API v4 클라이언트로 추가된 변수 (#195. 비어 있어도 컨텍스트는 기동하며, 실제 호출이 `401`로 실패):

| 변수 | 기본값 | 설명 |
|---|---|---|
| `SOLVEDAC_CLIENT_ID` | (빈 값) | solved.ac 콘솔에서 발급한 클라이언트 ID. 모든 요청의 `x-client-id` 헤더. **개발·운영 클라이언트를 따로 발급** — 앱 공용 예산이 클라이언트 단위라 개발 서버 호출이 운영 예산을 깎지 않게 한다 |
| `SOLVEDAC_CLIENT_SECRET` | (빈 값) | 위 클라이언트의 시크릿. 모든 요청의 `x-client-secret` 헤더 |

들어가는 시점은 개발 서버가 #195, 운영 서버가 운영 전환 때입니다. #196 에서 같은 값을 solved.ac 로그인 registration 에도 씁니다.

> 파트너 자격증명 로테이션 절차는 `docs/linearsolve-partner/OPERATIONS.md` (gitignore 대상, 로컬 전용).

> ⚠️ **`LINEARSOLVE_OIDC_ISSUER_URI`는 빈 값을 허용하지 않습니다.** 비어 있으면
> `IllegalArgumentException: issuer cannot be empty`로 애플리케이션이 **기동 실패**합니다(실측 확인).
> `HIARC_OFFICIAL_SOLVEDAC_USER_ID` 가 틀리면 롤오버 때 공식 계정도 강등되므로 반드시 확인하세요.

> **보안 주의**: 저장소 루트의 `.env.dev`/`.env.prod`는 실제 시크릿을 담은 로컬 전용 파일입니다 (`.gitignore`의 `.env*` 패턴으로 git 추적 제외 — 커밋 금지). 이 파일들의 값을 문서·코드·로그로 복사하지 마세요.

## 로깅 / 모니터링 현황

상세는 [LOGGING.md](LOGGING.md)를 보세요. 요약하면:

**있는 것**

- **프로필별 logback 설정** — `src/main/resources/logback-spring.xml`. `<springProfile>` 세 블록(`local`/`test`/`prod`)이
  레벨만 가릅니다. appender는 CONSOLE 하나뿐이고 커스텀 패턴·파일 appender·`AsyncAppender`는 없습니다
  (Boot 기본 패턴의 ISO-8601 타임스탬프가 awslogs multiline 정규식의 기준이라 손대면 스택트레이스가 쪼개집니다).
- **HTTP 요청 로깅** — `global/logging/RequestLoggingFilter`가 모든 요청을 `[REQUEST] GET /studies/1 200 (0.123s)` 한 줄로
  남깁니다. `@Order(HIGHEST_PRECEDENCE)`라 Security 필터 체인보다 앞에 섭니다. 본문은 읽지 않습니다.
  제외 경로는 `/actuator`·`/swagger-ui`·`/v3/api-docs`·`/favicon.ico` 접두사.
- **Actuator health** — `spring-boot-starter-actuator`. `health` **하나만** 노출하고 `show-details: never`입니다.
  `WebSecurityConfig`에서 `/actuator/health`만 permitAll.
- **CloudWatch Logs 연동** — `docker-compose.{dev,prod}.yml`의 `server` 서비스가 **awslogs 도커 로그 드라이버**로
  stdout을 `/hiarc/dev/server`·`/hiarc/prod/server`에 보냅니다. 인증은 도커 데몬이 EC2 인스턴스 역할로 처리하며
  **앱에는 AWS 의존성이 없습니다**. `redis` 컨테이너는 기본 `json-file` 드라이버 그대로입니다.
  > ⚠️ awslogs 전환 후에는 `docker logs`가 동작하지 않습니다. 로그 조회는 CloudWatch뿐입니다.

**없는 것**

- MDC / traceId — 요청 단위 상관관계 없음
- 메트릭 스택 — Micrometer·Prometheus·Sentry 없음 (Actuator는 health만)
- CloudWatch 메트릭 필터·알람 — 에러율/5xx 알람 없음
- JSON 구조화 로깅 — 사람이 읽는 텍스트 포맷

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [DEPLOYMENT.md](DEPLOYMENT.md) - CI/CD 파이프라인
- [LOGGING.md](LOGGING.md) - 로깅 체계, CloudWatch Logs 연동, AWS 사전 작업
- [SECURITY.md](SECURITY.md) - 프로필별 Security 구성 차이
