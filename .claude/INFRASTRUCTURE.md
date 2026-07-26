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
- **Redis**: 각 컴포즈에 `redis:alpine` 컨테이너. 용도는 Refresh Token 저장 **전용**이며 `@Cacheable` 캐싱은 없습니다.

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

`Dockerfile`: `amazoncorretto:17` 베이스, `build/libs/*.jar` 복사, `TZ=Asia/Seoul`.

## Spring 프로필 구조

`application.yml`:

```yaml
spring:
  profiles:
    active: local          # 기본값
    group:
      test: test, datasource
      prod: prod, datasource
    include: [security, aws]   # 모든 환경에서 항상 포함
  jpa:
    open-in-view: false
```

| 프로필 | 용도 | 특징 |
|--------|------|------|
| `local` (기본) | 로컬 개발 | 전용 yml 없음. `datasource` 그룹 미포함 → DB 설정은 직접 구성 필요. `LocalWebSecurityConfig`로 **전부 permitAll** |
| `test` | **dev 서버** (주의: 테스트 코드용이 아님) | `ddl-auto: update`, 쿠키명 `test-access`/`test-refresh`, Swagger 활성 |
| `prod` | 운영 서버 | `ddl-auto: none`, 쿠키명 `access`/`refresh`, **Swagger 비활성** |
| `security` | (항상 포함) | Google OAuth2 등록, `jwt.*`, `cookie.domain`, `forward-headers-strategy: framework` |
| `aws` | (항상 포함) | S3 버킷, Lambda 함수명 |
| `datasource` | (test/prod 그룹) | PostgreSQL(`POSTGRESQL_*` env), Redis host `redis` |

### 설정 파일 목록 (`src/main/resources/`)

- `application.yml` — 프로필 그룹, 멀티파트 25MB, OSIV off
- `application-security.yml` — OAuth2/JWT/쿠키
- `application-datasource.yml` — PostgreSQL + Redis (구 H2 설정은 주석 처리됨)
- `application-prod.yml` / `application-test.yml` — 환경별 오버라이드
- `application-aws.yml` — S3/Lambda

### 환경 변수

모든 시크릿은 yml에서 `${ENV_VAR}` 참조로 주입되며, EC2에서는 컴포즈의 `env_file: .env`로 공급됩니다. 주요 변수: `POSTGRESQL_HOST/PORT/DATABASE/USER/PASSWORD`, `JWT_SECRET_KEY`, `GOOGLE_OAUTH2_CLIENT_ID/SECRET`, `COOKIE_DOMAIN`, `S3_BUCKET_NAME`, `LAMBDA_*_NAME`, `BOJ_USERNAME/PASSWORD`.

> **보안 주의**: 저장소 루트의 `.env.dev`/`.env.prod`는 실제 시크릿을 담은 로컬 전용 파일입니다 (`.gitignore`의 `.env*` 패턴으로 git 추적 제외 — 커밋 금지). 이 파일들의 값을 문서·코드·로그로 복사하지 마세요.

## 로깅 / 모니터링 현황

- 커스텀 logback 설정 없음 — Spring Boot 기본 로깅. 유일한 오버라이드는 `application.yml`의 `com.hiarc.hiarc.global.crawling: debug`
- HTTP 요청 로깅 필터·MDC 없음. 예외 발생 시 `GlobalExceptionHandler`가 `[METHOD] URI`와 함께 로깅하는 것이 전부
- Actuator, Prometheus, Sentry 등 모니터링 스택 **없음**

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [DEPLOYMENT.md](DEPLOYMENT.md) - CI/CD 파이프라인
- [SECURITY.md](SECURITY.md) - 프로필별 Security 구성 차이
