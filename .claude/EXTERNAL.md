# EXTERNAL.md

이 문서는 HIARC-Platform-BE 프로젝트의 외부 서비스 연동을 설명합니다.

## 개요

외부 통신은 크게 네 갈래입니다:

1. **AWS Lambda 경유** — BOJ 스크래핑을 별도 Lambda 함수에 위임하고, 이 서버는 AWS SDK로 Lambda를 호출만 합니다
2. **OIDC (LinearSolve)** — 로그인. Spring Security OAuth2 Client가 discovery로 endpoint를 해결합니다 ([SECURITY.md](SECURITY.md))
3. **SMTP** — 홍익대 이메일 인증 코드 발송 (`spring-boot-starter-mail`)
4. **LinearSolve 파트너 API** — 서버-투-서버 REST 호출. **이 프로젝트의 유일한 HTTP 클라이언트**입니다 (아래 6절)

**solved.ac 연동은 전부 제거됐습니다.** 소속 확인(`RestTemplate` 직접 호출)은 홍익대 이메일 인증으로 대체됐고,
레이팅용 티어·문제 수 조회(Lambda 위임)는 LinearSolve 파트너 API로 옮겨졌습니다 (아래 6절).
**Feign/WebClient는 사용하지 않습니다.** HTTP 호출은 LinearSolve 파트너 API 한 곳뿐이고, 거기서는
Spring Framework 7의 `RestClient` + HTTP Interface(`@HttpExchange` · `@ImportHttpServices`)를 씁니다.
Discord 연동은 없습니다.

```
global/
├── aws/          LambdaService, S3Service
├── boj/          BojService
├── mail/         MailSender, JavaMailSenderAdapter, EmailVerificationMailFactory
├── linearsolve/  LinearSolvePartnerService, api/, dto/, support/
├── config/       AwsConfig, LinearSolveClientConfig
└── properties/   S3Properties, LambdaProperties, MailProperties, EmailVerificationProperties,
                  LinearSolvePartnerProperties
```

---

## 1. AWS 공통 설정

`global/config/AwsConfig.java` — `LambdaClient`, `S3Client`, `S3Presigner` 빈 등록. 리전 `AP_NORTHEAST_2`, 자격 증명은 기본 credentials chain (코드에 정적 키 없음).

프로퍼티 (`application-aws.yml`, 프로필 `aws`는 항상 include):

```yaml
aws:
  s3:
    bucket: ${S3_BUCKET_NAME:}
  lambda:
    functions:
      scraper: ${LAMBDA_SCRAPER_NAME:}
      solved-tier: ${LAMBDA_SOLVED_TIER_NAME:}
      solved-problem-stats: ${LAMBDA_SOLVED_PROBLEM_STATS_NAME:}
```

## 2. Lambda 호출 (LambdaService)

`global/aws/LambdaService.java`:

```java
public JsonNode invokeLambda(String functionName, String payloadJson) {
    // InvocationType.REQUEST_RESPONSE로 동기 호출
    // 응답의 errorMessage 필드 존재 → RuntimeException
    // statusCode != 200 → RuntimeException
    // body 필드를 JsonNode로 파싱해 반환
}
```

Lambda 함수 응답 규격: `{ "statusCode": 200, "body": "<JSON string>" }` (API Gateway 프록시 형식).

## 3. ~~solved.ac 연동~~ (제거됨)

`global/solvedac/` 패키지는 삭제됐습니다. 이 서버에 solved.ac로 가는 경로는 코드에도 설정에도 없습니다.

| 옛 경로 | 무엇이 대신하나 |
|---|---|
| `SolvedAcService.fetchTier(handle)` — Lambda `solved-tier` | `LinearSolvePartnerService.fetchTiers(handles)` (§6, 200명 배치) |
| `SolvedAcService.fetchProblemStats(handle)` — Lambda `solved-problem-stats` | `LinearSolvePartnerService.fetchSolvedStats(handles, from, to)` (§6, **기간 증분**) |
| `validateHandle(handle)` — 홍익대 조직 소속 검증 | 홍익대 이메일 인증 ([SECURITY.md](SECURITY.md)). 에러 코드 `BOJ4001~4003`도 제거 |

`application-aws.yml`의 `aws.lambda.functions`에서 `solved-tier`·`solved-problem-stats` 두 항목이 사라졌습니다.
`scraper`는 남습니다 — BOJ 스크래핑(§4)이 계속 씁니다. 배포 환경의 `LAMBDA_SOLVED_TIER_NAME`·
`LAMBDA_SOLVED_PROBLEM_STATS_NAME` 환경변수는 **더 이상 읽히지 않으므로** 정리 대상입니다.

## 3-1. SMTP 메일 발송 (MailSender)

홍익대 이메일 인증 코드 발송에만 사용합니다.

| 구성요소 | 역할 |
|---|---|
| `MailSender` | 발송 경계 인터페이스. 통합 테스트는 `IntegrationTestSupport`에서 `@MockitoBean`으로 대체 |
| `JavaMailSenderAdapter` | 스프링 `JavaMailSender` 구현. 실패를 `EMAIL_SEND_FAILED`로 감쌈 |
| `EmailVerificationMailFactory` | 제목·본문 생성 (텍스트 블록 — 템플릿 엔진 미도입) |

- 설정은 `application-mail.yml`(프로필 `mail`, 항상 include). SMTP connection/read/write 타임아웃 **5초**.
- **발송은 동기**입니다 — 비동기면 발송 실패가 조용히 묻히기 때문입니다.
- 자격증명(`MAIL_SMTP_*`)이 없어도 컨텍스트는 기동합니다(전부 빈 기본값 허용). 실제 발송 시점에만 실패합니다.

## 4. BOJ 스크래핑 (BojService)

`global/boj/BojService.java` — `scrapeBojAssignmentScoreboards(requiredUrl, practiceUrl)`이 Lambda `scraper` 함수를 호출(최대 5회 재시도)해 그룹 연습 스코어보드를 `BojAssignmentScoreboardDto`로 파싱합니다. 스터디 과제 채점(`StudyAsyncService`)에 사용됩니다.

`application.yml`의 `boj.username/password`(`BOJ_USERNAME`/`BOJ_PASSWORD`) 프로퍼티가 있으나, 실제 스크래핑은 Lambda에 위임되어 있습니다.

## 5. S3 (S3Service)

`global/aws/S3Service.java` — 파일은 서버를 거치지 않고 **presigned URL로 클라이언트가 직접 업로드/다운로드**합니다:

| 메서드 | 유효기간 |
|--------|----------|
| `generateUploadPresignedUrl(key, contentType)` | 10분 (PUT) |
| `generateDownloadPresignedUrl(key)` | 60분 (GET) |
| `delete(key)` | — |

첨부/이미지 메타데이터는 `domain/common/`의 `Attachment`, `Image` 엔티티로 관리하며, 공지사항 등에서 `PresignedUrlResponse`로 URL을 내려줍니다. 멀티파트 최대 크기는 25MB (`application.yml`).

## 6. LinearSolve 파트너 API (LinearSolvePartnerService)

서버-투-서버 REST 호출입니다.

**레이팅 배치가 이 파사드를 호출합니다.** `RatingBatchScheduler`가 15분마다 두 메서드를 부릅니다 ([SCHEDULER.md](SCHEDULER.md)):

| 호출 | 목적 | 분할 |
|---|---|---|
| `fetchTiers(handles)` | 회원 티어 갱신 | **파사드가 분할하지 않습니다.** 200명 초과 시 `LINEARSOLVE_TOO_MANY_HANDLES` — 도메인이 잘라서 부릅니다 |
| `fetchSolvedStats(handles, from, to)` | 기간 내 푼 문제 집계 → 점수 | 파사드가 200명씩 자동 분할·병합. 기간은 호출자가 1일 이하로 잘라 줍니다 |

스터디·공지 경로(`studies`, `notices`, `scoreboard`)는 아직 호출자가 없습니다 — 이후 이슈에서 붙습니다.

| 구성요소 | 역할 |
|---|---|
| `global/linearsolve/LinearSolvePartnerService` | **도메인이 쓰는 유일한 진입점**. 제약 검증·분할 병합·누락 핸들 처리·응답 스키마 검증 |
| `global/linearsolve/api/` | `@HttpExchange` 인터페이스 4종 (users · scoreboard · studies · notices). 도메인에서 직접 주입하지 마세요 |
| `global/linearsolve/support/` | `LinearSolveErrorHandler`(오류 변환), `LinearSolveRequestGuard`(사전 검증·청크), `LinearSolveRateLimitLogger`, `LinearSolveJsonMappers`(snake_case) |
| `global/config/LinearSolveClientConfig` | `@ImportHttpServices` 그룹 등록 + 토큰 인증 + 컨버터·에러 핸들러 배선 |

### 인증 — `client_credentials`

OIDC 로그인과 **별개의 자격증명**입니다 (`LINEARSOLVE_PARTNER_CLIENT_ID/SECRET`). 토큰은 1시간 만료이고 **refresh 토큰이 없어** 만료 시 재발급뿐입니다.

재발급은 Spring Security의 `ClientCredentialsOAuth2AuthorizedClientProvider`가 담당합니다. 단 **기본 설정 그대로 쓰면 안 됩니다** — 기본 매니저는 principal을 `SecurityContextHolder`에서 꺼내 토큰을 HTTP 세션에 담기 때문에, 스케줄러에서는 동작하지 않고 요청 스레드에서는 로그인 회원 수만큼 토큰을 발급받습니다. `LinearSolveClientConfig`가 두 가지를 바꿉니다:

- `AuthorizedClientServiceOAuth2AuthorizedClientManager` + 인메모리 저장 (서블릿 요청 불필요)
- **고정 principal** (`hiarc-linearsolve-partner`) → 프로세스 전체에 토큰 1개만 캐싱

`client_secret` 로테이션은 코드가 아니라 **환경변수 교체 + 재배포**입니다. 이전 시크릿은 교체 즉시 무효가 되므로 교체 시각을 배포 시각에 맞춰 LinearSolve에 미리 통보해야 합니다. 상세 절차는 `docs/linearsolve-partner/OPERATIONS.md` (gitignore 대상 — 저장소에 없으면 담당자에게 요청하세요).

### 규약

- Base path `/api/partner/v1/`, 시각은 ISO-8601, 기간은 **`[from, to)` 반개구간**
- `solved-stats`는 **최대 200명/호출 · 기간 최대 1일** (`LinearSolveRequestGuard`가 호출 전에 검증)
- 요청·응답 JSON은 전부 snake_case — DTO에 `@JsonProperty`를 붙이지 않고 `LinearSolveJsonMappers.snakeCase`가 그룹 단위로 처리합니다
- **문제 식별자에 `boj_id`가 없습니다.** 매칭은 `id`(UUID) 기준 — BOJ 번호 의존 로직은 이식 불가
- 오류는 `{"error":{"code","message","detail"}}` → `ErrorStatus.LINEARSOLVE_*` (외부 장애는 502, 사전 검증 실패만 4xx)
- **429 자동 재시도는 없습니다.** 호출자가 스케줄러라 다음 주기에 재시도됩니다. 레이팅 배치는 실패한 회원의
  커서를 전진시키지 않는 방식으로 재시도를 보장합니다 ([SCHEDULER.md](SCHEDULER.md))

### 설정

`application-linearsolve.yml` (프로필 `linearsolve`, 항상 include). base URL·타임아웃은 Boot의 HTTP Service Client 프로퍼티가 담당합니다:

```yaml
spring:
  http:
    serviceclient:
      linearsolve-partner:
        base-url: ${LINEARSOLVE_PARTNER_BASE_URL:}
        connect-timeout: 3s
        read-timeout: 15s
```

> `spring.http.serviceclient.*` 지원은 `spring-boot-restclient` 모듈에 있습니다. `spring-boot-starter-webmvc`만으로는 붙지 않아 build.gradle에 별도 추가했습니다.

> **명세 공백 2건** (LinearSolve 확인 필요): `GET /users?handles=`의 응답 형태, `PUT /studies/{id}/members`의 요청 바디 스키마. 코드에 가정과 주석을 남겨 뒀습니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [SCHEDULER.md](SCHEDULER.md) - Lambda 호출을 트리거하는 스케줄러
- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - 환경변수 주입 방식
- `docs/linearsolve-partner/OPERATIONS.md` - 파트너 시크릿 수령·로테이션 절차 (gitignore 대상, 로컬 전용)
