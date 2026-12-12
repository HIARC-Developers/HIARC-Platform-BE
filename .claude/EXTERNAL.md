# EXTERNAL.md

이 문서는 HIARC-Platform-BE 프로젝트의 외부 서비스 연동을 설명합니다.

## 개요

외부 통신은 크게 네 갈래입니다:

1. **solved.ac OAuth2** — 로그인(#196). Spring Security OAuth2 Client 가 인가 코드와 토큰 교환을 맡고, 사용자 정보는 아래 7절의
   `SolvedAcFacade.fetchMe` 로 받습니다. OIDC 가 아니라 discovery 가 없어 엔드포인트를 설정에 직접 적습니다 ([SECURITY.md](SECURITY.md))
2. **SMTP** — 홍익대 이메일 인증 코드 발송 (`spring-boot-starter-mail`)
3. **LinearSolve 파트너 API** — 서버-투-서버 REST 호출 (아래 6절)
4. **solved.ac API v4** — 서버-투-서버 REST 호출 (아래 7절). 로그인 직후 `/me`, 레이팅 갱신 큐가 `/users/{handle}`·활동 피드를 부릅니다

HTTP 클라이언트는 3·4 두 개뿐입니다.

여기에 **S3**가 더 붙지만 나가는 트래픽이라기보다 스토리지 접근이라 따로 셉니다 (§5). AWS SDK는 **S3 전용**입니다.

**AWS Lambda 연동은 전부 제거됐습니다.** BOJ 스크래핑을 Lambda에 위임하던 경로가 LinearSolve 스코어보드 조회로
교체되면서 `LambdaService`·`LambdaProperties`·`LambdaClient` 빈·`awssdk:lambda` 의존이 모두 사라졌습니다.
(그 스코어보드 자동 채점도 #192 에서 지웠습니다 — §4.)
원래 목적(cold start IP 변동으로 rate limit 우회)이 파트너십으로 소멸했습니다. **S3 계열은 그대로 남습니다.**

**옛 solved.ac 연동은 제거됐습니다 (§3).** 소속 확인(`RestTemplate` 직접 호출)은 홍익대 이메일 인증으로 대체됐고,
레이팅용 티어·문제 수 조회(Lambda 위임)는 LinearSolve 파트너 API로 옮겨졌습니다 (아래 6절). 지금의 `global/solvedac/`는
#195 에서 새로 만든 API v4 클라이언트입니다 (아래 7절).
**Feign/WebClient는 사용하지 않습니다.** HTTP 호출은 LinearSolve 파트너 API와 solved.ac API 두 곳이고, 둘 다
Spring Framework 7의 `RestClient` + HTTP Interface(`@HttpExchange` · `@ImportHttpServices`)를 씁니다.
Discord 연동은 없습니다.

```
global/
├── aws/          S3Service
├── mail/         MailSender, JavaMailSenderAdapter, EmailVerificationMailFactory
├── linearsolve/  LinearSolvePartnerService, api/, dto/, support/
├── solvedac/     SolvedAcFacade, 결과 record, api/, dto/, support/, exception/
├── config/       AwsConfig, LinearSolveClientConfig, SolvedAcClientConfig
└── properties/   S3Properties, MailProperties, EmailVerificationProperties,
                  LinearSolvePartnerProperties, SolvedAcProperties
```

---

## 1. AWS 공통 설정

`global/config/AwsConfig.java` — `S3Client`, `S3Presigner` 빈 등록. 리전 `AP_NORTHEAST_2`, 자격 증명은 기본 credentials chain (코드에 정적 키 없음).

프로퍼티 (`application-aws.yml`, 프로필 `aws`는 항상 include):

```yaml
aws:
  s3:
    bucket: ${S3_BUCKET_NAME:}
```

## 2. ~~Lambda 호출~~ (제거됨)

`global/aws/LambdaService.java`·`global/properties/LambdaProperties.java`·`AwsConfig`의 `LambdaClient` 빈이
모두 삭제됐고, `build.gradle`의 `software.amazon.awssdk:lambda` 의존도 빠졌습니다. `aws.lambda.*` 프로퍼티도 없습니다.

| 옛 Lambda 함수 | 무엇이 대신하나 |
|---|---|
| `scraper` — BOJ 그룹 스코어보드 스크래핑 | 없음. 이를 대신하던 LinearSolve 스코어보드 자동 채점도 #192 에서 지웠습니다 (§4) |
| `solved-tier` | `LinearSolvePartnerService.fetchTiers(handles)` (§6) |
| `solved-problem-stats` | `LinearSolvePartnerService.fetchSolvedStats(handles, from, to)` (§6) |

배포 환경의 `LAMBDA_SCRAPER_NAME`·`LAMBDA_SOLVED_TIER_NAME`·`LAMBDA_SOLVED_PROBLEM_STATS_NAME` 환경변수는
**더 이상 읽히지 않으므로** 정리 대상입니다. AWS 콘솔의 Lambda 함수 3종도 삭제 대상입니다 —
`docs/linearsolve-scoreboard/OPERATIONS.md` 참고.

## 3. ~~옛 solved.ac 연동~~ (제거됨)

옛 `global/solvedac/`(`SolvedAcService`)는 삭제됐습니다. 같은 이름의 지금 패키지는 #195 에서 새로 만든 API v4 클라이언트로,
옛 코드와 관계가 없습니다 (§7).

| 옛 경로 | 무엇이 대신하나 |
|---|---|
| `SolvedAcService.fetchTier(handle)` — Lambda `solved-tier` | `LinearSolvePartnerService.fetchTiers(handles)` (§6, 200명 배치) |
| `SolvedAcService.fetchProblemStats(handle)` — Lambda `solved-problem-stats` | `LinearSolvePartnerService.fetchSolvedStats(handles, from, to)` (§6, **기간 증분**) |
| `validateHandle(handle)` — 홍익대 조직 소속 검증 | 홍익대 이메일 인증 ([SECURITY.md](SECURITY.md)). 에러 코드 `BOJ4001~4003`도 제거 |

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

## 4. ~~BOJ 스크래핑~~ (제거됨)

`global/boj/` 패키지(`BojService` + DTO 3종)는 삭제됐습니다. 스터디 과제 채점은 한때 LinearSolve 스코어보드
조회로 옮겨졌다가 **#192 에서 자동 채점 자체를 지웠습니다.** 지금은 강사가 과제 링크를 받은 그대로 등록하고,
수강생의 과제 달성은 강사가 수강생 상태 수정 API로 직접 표시합니다. 링크 형식 검증(`BOJ4004`)도 없습니다. 빈 링크만 요청 DTO 의 `@NotBlank` 로 막습니다(`COMMON400`).

`application.yml`의 `boj.username`/`boj.password`(`BOJ_USERNAME`/`BOJ_PASSWORD`) 프로퍼티도 제거했습니다 —
스크래핑이 Lambda 위임이라 애초에 읽히지 않던 값입니다.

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

**지금은 부르는 곳이 없습니다.** 예전에는 `RatingBatchScheduler`가 15분마다 두 메서드를 불렀고, 레이팅이 solved.ac 로 옮겨 가면서
그 배치를 지웠습니다([SCHEDULER.md](SCHEDULER.md)). 운영 전환 뒤 되돌릴 일에 대비해 파사드와 설정은 남겨 두고, 이 연동 전체는
안정화를 확인한 뒤 LinearSolve 잔여 제거(#198)에서 지웁니다:

| 호출 | 목적 | 분할 |
|---|---|---|
| `fetchTiers(handles)` | 회원 티어 갱신 | **파사드가 분할하지 않습니다.** 200명 초과 시 `LINEARSOLVE_TOO_MANY_HANDLES` — 도메인이 잘라서 부릅니다 |
| `fetchSolvedStats(handles, from, to)` | 기간 내 푼 문제 집계 → 점수 | 파사드가 200명씩 자동 분할·병합. 기간은 호출자가 1일 이하로 잘라 줍니다 |

> **걷어낸 연동 (#192).** 스터디 과제 자동 채점(`fetchScoreboard`), 스터디 프로비저닝(`createStudy`·`syncStudyMembers`),
> 스터디 공지 동기화(`upsertNotice`·`deleteNotice`), 학회원 팀 자동 가입(`joinTeam`)과 그 이벤트 리스너·`@HttpExchange`
> 인터페이스·DTO를 모두 지웠습니다. 그 기능이 쓰던 컬럼은 additive 규칙에 따라 DB에 남아 있지만 엔티티 매핑에서는
> 빠졌습니다 — `lecture.required_assignment_id`·`practice_assignment_id`(V11), `study.linear_solve_study_id`·
> `members_synced_at`(V12), `announcement.linear_solve_*` 4종(V13). 지운 리스너 앞으로 남은 미완료 이벤트 발행은
> V15 가 완료 처리합니다. 운영 경위는 `docs/linearsolve-*/OPERATIONS.md` 머리말을 보세요.

| 구성요소 | 역할 |
|---|---|
| `global/linearsolve/LinearSolvePartnerService` | **도메인이 쓰는 유일한 진입점**. 제약 검증·분할 병합·누락 핸들 처리·응답 스키마 검증 |
| `global/linearsolve/api/` | `@HttpExchange` 인터페이스 `LinearSolveUserApi` 하나 (users). 도메인에서 직접 주입하지 마세요 |
| `global/linearsolve/support/` | `LinearSolveErrorHandler`(오류 변환), `LinearSolveRequestGuard`(사전 검증·청크), `LinearSolveRateLimitLogger`, `LinearSolveJsonMappers`(snake_case), `LinearSolveHandles`(`[GOOGLE]` 핸들 제외) |
| `global/config/LinearSolveClientConfig` | `@ImportHttpServices` 그룹 등록 + 토큰 인증 + 컨버터·에러 핸들러 배선 |

### 인증 — `client_credentials`

로그인과는 관계없는 자격증명입니다 (`LINEARSOLVE_PARTNER_CLIENT_ID/SECRET`). 토큰은 1시간 만료이고 **refresh 토큰이 없어** 만료 시 재발급뿐입니다.

재발급은 Spring Security의 `ClientCredentialsOAuth2AuthorizedClientProvider`가 담당합니다. 단 **기본 설정 그대로 쓰면 안 됩니다** — 기본 매니저는 principal을 `SecurityContextHolder`에서 꺼내 토큰을 HTTP 세션에 담기 때문에, 스케줄러에서는 동작하지 않고 요청 스레드에서는 로그인 회원 수만큼 토큰을 발급받습니다. `LinearSolveClientConfig`가 두 가지를 바꿉니다:

- `AuthorizedClientServiceOAuth2AuthorizedClientManager` + 인메모리 저장 (서블릿 요청 불필요)
- **고정 principal** (`hiarc-linearsolve-partner`) → 프로세스 전체에 토큰 1개만 캐싱

`client_secret` 로테이션은 코드가 아니라 **환경변수 교체 + 재배포**입니다. 이전 시크릿은 교체 즉시 무효가 되므로 교체 시각을 배포 시각에 맞춰 LinearSolve에 미리 통보해야 합니다. 상세 절차는 `docs/linearsolve-partner/OPERATIONS.md` (gitignore 대상 — 저장소에 없으면 담당자에게 요청하세요).

### 규약

- Base path `/api/partner/v1/`, 시각은 ISO-8601, 기간은 **`[from, to)` 반개구간**
- **모든 엔드포인트 경로는 `/`로 끝나야 합니다** (명세 v0.5.2 §02). 슬래시를 빼면 Django가 `301`을 돌려주는데,
  `GET`은 리다이렉트를 따라가 성공하는 것처럼 보이지만 `POST`·`PUT`은 본문이 유실되어 라우팅 미스로 떨어집니다 —
  2026-08-23에 `POST /studies`가 Django 기본 **HTML** 404를 받아 스터디 프로비저닝이 조용히 실패한 원인입니다.
  `@HttpExchange` 애너테이션 경로에 슬래시가 빠지지 않았는지 확인하세요
- `solved-stats`는 **최대 200명/호출 · 기간 최대 1일** (`LinearSolveRequestGuard`가 호출 전에 검증)
- 요청·응답 JSON은 전부 snake_case — DTO에 `@JsonProperty`를 붙이지 않고 `LinearSolveJsonMappers.snakeCase`가 그룹 단위로 처리합니다
- **문제 식별자에 `boj_id`가 없습니다.** 매칭은 `id`(UUID) 기준 — BOJ 번호 의존 로직은 이식 불가.
  사용자·`solved-stats` 응답에는 문제 단위 데이터가 없어 예전 레이팅 배치는 해당하지 않았습니다
- 오류는 `{"error":{"code","message","detail"}}` → `ErrorStatus.LINEARSOLVE_*` (외부 장애는 502, 사전 검증 실패만 4xx).
  매핑은 **상태 코드가 아니라 봉투의 `code`를 먼저** 봅니다 — 같은 422에 `invalid_range`와 `invalid_request`가 함께 오기
  때문입니다. **4xx인데 본문이 봉투가 아니면**(예: HTML) 요청이 API에 닿지도 못한 것이라
  `LINEARSOLVE_ENDPOINT_UNAVAILABLE`로 넘기고 `Content-Type`·`Server` 헤더를 로그에 남깁니다
- **`[GOOGLE]` 접두사가 붙은 핸들은 파트너 API로 보내지 않습니다** (`LinearSolveHandles`). V14가 레거시 Google 회원의
  `linear_solve_handle`에 붙인 표식이며, 보내면 요청 **전체가 422로 거부**되어 같은 청크의 정상 핸들까지 함께 실패합니다
- **429 자동 재시도는 없습니다.** 예전 호출자가 스케줄러라 다음 주기에 재시도됐습니다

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

> `GET /users/?handles=`의 응답 형태 **명세 공백은 2026-08-26 dev 실측으로 해소**됐습니다(이슈 #189) —
> §4.2 solved-stats와 같은 봉투(`users` 핸들 맵 + `missing_handles`)이며, 초기 가정(`{"results": [...]}`)은
> 틀린 것으로 확인되어 교정했습니다. 명세서에는 아직 예시가 없으므로 LinearSolve에 문서화를 요청해 두세요.

> 참조 명세는 `docs/LinearSolve-Partner-API-개발명세서-초안-v0.5.2.md` (`/docs`는 gitignore 대상).
> 지금 쓰는 경로는 §4.1 · §4.2(사용자 티어·기간별 풀이 통계)뿐입니다. §3 의 스코어보드·스터디·공지·팀 멤버 관리
> 경로는 연동했다가 #192 에서 지웠습니다.
>
> 스코프는 명세서 §2 기준 4종이지만 **registration scope 목록에는 `partner.users.read` 하나만** 올립니다.
> `partner.scoreboard.read` · `partner.studies.write` · `partner.members.write` 는 #192 에서 쓰는 곳이 사라져 뺐습니다.
> 부여받은 스코프의 일부만 요청하는 것은 토큰 발급에 문제가 없습니다.
>
> ⚠️ 스코프를 **늘릴** 때는 **LinearSolve 가 우리 `client_id` 에 부여했는지 먼저 확인**하세요. 부여 전에 넣으면
> django-oauth-toolkit 이 토큰 발급 자체를 `invalid_scope` 로 거절해 **파트너 연동 전체가 죽습니다.**
> 실제로 #173 에서 `partner.members.write` 를 이 순서 때문에 일부러 비워 뒀습니다.

## 7. solved.ac API v4 (SolvedAcFacade)

서버-투-서버 REST 호출입니다. 기준은 solved.ac API 한국어 레퍼런스(v4), 호스트는 `https://solved.ac`입니다.
부르는 곳은 두 군데입니다.

- 로그인: `SolvedAcOAuth2UserService` 가 토큰 교환 직후 `fetchMe(accessToken)`(`INTERACTIVE`)로 계정 번호와 핸들을 받습니다.
- 레이팅 갱신 큐: `MemberRatingRefresher` 가 `fetchUser(handle, BATCH)`, `SolvedActivityFeedReader` 가 `fetchActivityFeed(handle, before, limit, BATCH)`
  를 부릅니다. 회원 한 명이 푼 문제 수가 그대로면 1유닛, 바뀌었으면 1 + 피드 페이지 수만큼 씁니다. 처리 순서와 실패 처리는
  [SCHEDULER.md](SCHEDULER.md) 레이팅 갱신 큐 절에 있습니다.

| 구성요소 | 역할 |
|---|---|
| `global/solvedac/SolvedAcFacade` | **도메인이 쓰는 유일한 진입점**. 호출 전 리미터 대기, 타임아웃·파싱 실패 변환, 응답 검증과 결과 타입 변환 |
| `global/solvedac/` 결과 타입 | `SolvedAcAccount`, `SolvedAcUser`, `SolvedAcFeedPage`, `SolvedAcFeedEvent`, `SolvedAcProblem`, 호출 목적 `SolvedAcCallPurpose` |
| `global/solvedac/api/` | `@HttpExchange` 인터페이스 `SolvedAcUserApi` 하나 (`/me`, `/users/{handle}`, `/users/{handle}/activity/feed`). 도메인에서 직접 주입하지 마세요 |
| `global/solvedac/support/` | `SolvedAcRateLimiter`(토큰 버킷), `SolvedAcRateLimitInterceptor`(응답 헤더로 보정), `SolvedAcErrorHandler`(오류 변환) |
| `global/solvedac/exception/` | 봉인된 `SolvedAcException`과 4종: `SolvedAcUserNotFoundException`, `SolvedAcRateLimitedException`, `SolvedAcAuthException`, `SolvedAcUnavailableException` |
| `global/config/SolvedAcClientConfig` | `@ImportHttpServices` 그룹 `solvedac` 등록 + 클라이언트 헤더·인터셉터·오류 변환 배선 |

### 인증

앱 인증은 **모든 요청의 `x-client-id`·`x-client-secret` 헤더**입니다 (`SOLVEDAC_CLIENT_ID`·`SOLVEDAC_CLIENT_SECRET`).
OAuth2 인터셉터는 없습니다. 사용자 대신 부르는 `/me`는 메서드 인자로 `Authorization: Bearer <access_token>`을 받고,
토큰을 빈·필드·DB·Redis·로그 어디에도 남기지 않습니다. 자격 증명이 비어 있으면 헤더를 붙이지 않고 기동 때 WARN만 남깁니다 —
컨텍스트는 뜨고 실제 호출이 `401`로 실패합니다. 개발·운영 클라이언트는 따로 발급받습니다(앱 공용 예산이 클라이언트 단위).

### 요청 예산 — `SolvedAcRateLimiter`

solved.ac는 토큰 버킷입니다. 호출자(주소)마다 600유닛, 초당 2유닛 충전이고 앱에는 사용자 토큰 없는 요청용 공용 예산 600유닛이 따로
있습니다(모두 클라이언트 배수에 비례). 넘기면 `429`와 `Retry-After`, 응답에는 늘 `X-RateLimit-Limit`·`X-RateLimit-Remaining`이 붙습니다.
우리 요청은 한 주소에서 나가므로 로컬 버킷 하나로 둘 다 지킵니다.

- 호출 목적 `INTERACTIVE`(사람이 기다림)는 잔량 1 이상이면 통과. 모자라면 필요한 대기가 **2초 이내**일 때만 기다렸다가 통과하고,
  2초를 넘으면 기다리지 않고 바로 `SolvedAcRateLimitedException`(`retryAfter` = 필요한 대기)
- `BATCH`는 **쓰고 난 뒤에도 `reserve` 이상**이 남고 배치 슬롯(`1 / batch-per-second`, 기본 625ms)이 열렸을 때만 통과.
  슬롯 한 칸보다 오래 기다려야 하면 바로 `SolvedAcRateLimitedException` — 워커가 회원을 큐 맨 앞에 되돌리면 됩니다
- `tryAcquire`(기다리지 않음), `canAcquire`(예산을 쓰지 않고 확인 — 워커가 큐에서 꺼낼지 정할 때), `availableTokens`(지표용)
- 인터셉터가 `X-RateLimit-Remaining`을 읽어 **로컬보다 작을 때만** 내리고, `429`면 `Retry-After`(초 또는 HTTP 날짜, 없으면 1초,
  1시간을 넘으면 1시간) 동안 모든 목적을 멈추고 잔량을 0으로 둡니다. 그 뒤 배치는 버킷이 `reserve` 위로 다시 찰 때까지 쉽니다
- **`Authorization`이 붙은 요청은 버킷에서 빼지 않고 보정도 정지도 하지 않습니다.** solved.ac가 그 요청을 사용자별 예산과
  사용자 토큰용 공용 예산(200배)에서 차감하기 때문입니다
- `X-RateLimit-Limit`이 처음 보이거나 바뀌면 한 번 기록하고, 설정한 `capacity`와 다르면 WARN 입니다(클라이언트 배수 실측 단서).
  잔량은 응답마다 DEBUG로 남습니다
- 서버가 한 대라 `synchronized`로 충분합니다. 기다리는 동안에는 잠금을 쥐지 않습니다

### 오류 변환

| 응답 | 예외 · `ErrorStatus` | 로그(`SolvedAcErrorHandler`) |
|---|---|---|
| `404` + 오류 봉투 | `SolvedAcUserNotFoundException` · `SOLVEDAC_USER_NOT_FOUND`(404) | INFO |
| `429` | `SolvedAcRateLimitedException(retryAfter)` · `SOLVEDAC_RATE_LIMITED`(503) | WARN |
| `401`·`403` | `SolvedAcAuthException` · `SOLVEDAC_AUTH_FAILED`(502) | ERROR |
| 그 밖의 4xx·5xx, 봉투 없는 `404` | `SolvedAcUnavailableException` · `SOLVEDAC_UNAVAILABLE`(502) | WARN |

- 오류 봉투는 `{"error":{"code","message","details"}}`입니다. **봉투 없는 404는 경로·프록시 문제**로 보고 "사용자 없음"으로 받지 않습니다
- 타임아웃·연결 실패·본문 파싱 실패, **필수 필드 누락이나 범위 밖 값**도 `SolvedAcUnavailableException`입니다. 0이나 기본값으로 메우지 않습니다.
  예외: 사용자 `tier`의 `null`은 명세가 정의한 Unrated라 0으로 옮깁니다
- 피드 `occurredAt`은 오프셋이 붙은 ISO-8601만 받습니다. 형식이 다르면 짐작하지 않고 실패합니다(시간대 표기는 실측 대상)
- 예외: `solved`·`unsolved` 이벤트의 `problem`이 `null`이면(명세가 허용) 페이지를 실패시키지 않고 문제 없는 이벤트로 넘기며 WARN을 남깁니다.
  페이지가 실패하면 레이팅 큐의 커서가 그 이벤트를 영영 넘지 못하기 때문입니다. 호출자는 점수 없이 커서만 옮깁니다
- 웹 요청에서 올라오면 `GlobalExceptionHandler`가 처리합니다. 요청 한도만 전용 핸들러가 WARN과 `Retry-After`(초, 올림)를 붙여 503으로 답합니다
- 로그에는 봉투의 `code: message`만 남기고 응답 본문 원문은 남기지 않습니다

### 설정

`application-solvedac.yml` (프로필 `solvedac`, 항상 include):

```yaml
spring:
  http:
    serviceclient:
      solvedac:
        base-url: https://solved.ac
        connect-timeout: 3s
        read-timeout: 10s

solvedac:
  client-id: ${SOLVEDAC_CLIENT_ID:}
  client-secret: ${SOLVEDAC_CLIENT_SECRET:}
  rate-limit:
    capacity: 600            # 클라이언트 배수가 있으면 곱한 값
    refill-per-second: 2     # 배수에 비례
    reserve: 120             # 배치가 남겨 두는 몫
    batch-per-second: 1.6    # 배치 호출 최대 속도(625ms 간격)
```

잘못된 버킷 값(capacity·충전·배치 속도 0 이하, reserve 가 capacity 이상)은 기동 때 막습니다.

### 테스트

`SolvedAcApiTestSupport`가 운영과 같은 `SolvedAcClientConfig.configure`를 `MockRestServiceServer`에 물린 빌더에 적용하므로,
클라이언트 헤더·인터셉터·오류 변환이 운영과 같은 경로로 검증됩니다. 리미터는 가짜 단조 시계(`SolvedAcTestClock`)로 돌아
실제로 자는 테스트가 없습니다. 통합 테스트는 `SolvedAcFacade`를 `@MockitoBean`으로 대체하고 base-url은 `https://solvedac.invalid`입니다.
테스트 리소스는 자격 증명을 일부러 비워 두어, `SolvedAcClientWiringTest`가 "자격 증명이 비어도 기동"을 함께 확인합니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [SCHEDULER.md](SCHEDULER.md) - solved.ac API 를 호출하는 레이팅 갱신 큐
- [EXCEPTION.md](EXCEPTION.md) - solved.ac 예외 4종이 `GeneralException`을 상속하는 이유
- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - 환경변수 주입 방식
- `docs/linearsolve-partner/OPERATIONS.md` - 파트너 시크릿 수령·로테이션 절차 (gitignore 대상, 로컬 전용)
