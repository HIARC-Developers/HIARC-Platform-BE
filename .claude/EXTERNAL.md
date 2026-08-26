# EXTERNAL.md

이 문서는 HIARC-Platform-BE 프로젝트의 외부 서비스 연동을 설명합니다.

## 개요

외부 통신은 크게 세 갈래입니다:

1. **OIDC (LinearSolve)** — 로그인. Spring Security OAuth2 Client가 discovery로 endpoint를 해결합니다 ([SECURITY.md](SECURITY.md))
2. **SMTP** — 홍익대 이메일 인증 코드 발송 (`spring-boot-starter-mail`)
3. **LinearSolve 파트너 API** — 서버-투-서버 REST 호출. **이 프로젝트의 유일한 HTTP 클라이언트**입니다 (아래 6절)

여기에 **S3**가 더 붙지만 나가는 트래픽이라기보다 스토리지 접근이라 따로 셉니다 (§5). AWS SDK는 **S3 전용**입니다.

**AWS Lambda 연동은 전부 제거됐습니다.** BOJ 스크래핑을 Lambda에 위임하던 경로가 LinearSolve 스코어보드 조회로
교체되면서 `LambdaService`·`LambdaProperties`·`LambdaClient` 빈·`awssdk:lambda` 의존이 모두 사라졌습니다.
원래 목적(cold start IP 변동으로 rate limit 우회)이 파트너십으로 소멸했습니다. **S3 계열은 그대로 남습니다.**

**solved.ac 연동도 전부 제거됐습니다.** 소속 확인(`RestTemplate` 직접 호출)은 홍익대 이메일 인증으로 대체됐고,
레이팅용 티어·문제 수 조회(Lambda 위임)는 LinearSolve 파트너 API로 옮겨졌습니다 (아래 6절).
**Feign/WebClient는 사용하지 않습니다.** HTTP 호출은 LinearSolve 파트너 API 한 곳뿐이고, 거기서는
Spring Framework 7의 `RestClient` + HTTP Interface(`@HttpExchange` · `@ImportHttpServices`)를 씁니다.
Discord 연동은 없습니다.

```
global/
├── aws/          S3Service
├── mail/         MailSender, JavaMailSenderAdapter, EmailVerificationMailFactory
├── linearsolve/  LinearSolvePartnerService, api/, dto/, support/
├── config/       AwsConfig, LinearSolveClientConfig
└── properties/   S3Properties, MailProperties, EmailVerificationProperties,
                  LinearSolvePartnerProperties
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
| `scraper` — BOJ 그룹 스코어보드 스크래핑 | `LinearSolvePartnerService.fetchScoreboard(assignmentId)` (§6, 과제당 1회) |
| `solved-tier` | `LinearSolvePartnerService.fetchTiers(handles)` (§6) |
| `solved-problem-stats` | `LinearSolvePartnerService.fetchSolvedStats(handles, from, to)` (§6) |

배포 환경의 `LAMBDA_SCRAPER_NAME`·`LAMBDA_SOLVED_TIER_NAME`·`LAMBDA_SOLVED_PROBLEM_STATS_NAME` 환경변수는
**더 이상 읽히지 않으므로** 정리 대상입니다. AWS 콘솔의 Lambda 함수 3종도 삭제 대상입니다 —
`docs/linearsolve-scoreboard/OPERATIONS.md` 참고.

## 3. ~~solved.ac 연동~~ (제거됨)

`global/solvedac/` 패키지는 삭제됐습니다. 이 서버에 solved.ac로 가는 경로는 코드에도 설정에도 없습니다.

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

`global/boj/` 패키지(`BojService` + DTO 3종)는 삭제됐습니다. 스터디 과제 채점은 LinearSolve 스코어보드
조회로 옮겨졌습니다 — `StudyAsyncService.fetchAndProcessAssignments`가 과제 2건(필수·선택)의 스코어보드를
각각 조회합니다 (§6).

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

**호출자는 다섯입니다** — 레이팅 배치, 스터디 과제 채점, 스터디 프로비저닝, 공지 동기화, 학회원 팀 가입.

`RatingBatchScheduler`가 15분마다 두 메서드를 부릅니다 ([SCHEDULER.md](SCHEDULER.md)):

| 호출 | 목적 | 분할 |
|---|---|---|
| `fetchTiers(handles)` | 회원 티어 갱신 | **파사드가 분할하지 않습니다.** 200명 초과 시 `LINEARSOLVE_TOO_MANY_HANDLES` — 도메인이 잘라서 부릅니다 |
| `fetchSolvedStats(handles, from, to)` | 기간 내 푼 문제 집계 → 점수 | 파사드가 200명씩 자동 분할·병합. 기간은 호출자가 1일 이하로 잘라 줍니다 |

`StudyAsyncService.fetchAndProcessAssignments`가 강사의 채점 요청마다 부릅니다:

| 호출 | 목적 | 비고 |
|---|---|---|
| `fetchScoreboard(assignmentId)` | 스터디 과제 채점 | **회차당 2회** — 필수·선택 문제셋이 LinearSolve 에서 과제 2건이다. 과제 ID는 등록 시점에 URL에서 파싱해 `Assignment`에 저장해 둔다 |

`StudyProvisionEventListener`가 스터디 구성 변경 이벤트마다 부릅니다 ([EVENT.md](EVENT.md)):

| 호출 | 목적 | 비고 |
|---|---|---|
| `createStudy(request)` | 스터디·조·스터디원 최초 생성 | `external_id`(우리 study id) 기준 **멱등** — 재시도해도 중복 생성되지 않습니다 |
| `syncStudyMembers(studyId, request)` | 조 편성·명단 갱신 | ⚠️ **full-sync.** 보낸 명단이 최종 상태가 되고 빠진 사람은 스터디에서 **제외**됩니다. 항상 전체 명단을 재구성해 보내야 합니다 (`StudyRosterAssembler`) |

`AnnouncementSyncEventListener`가 공지 변경 이벤트마다 부릅니다:

| 호출 | 목적 | 비고 |
|---|---|---|
| `upsertNotice(studyId, externalId, request)` | 스터디 공지 생성·갱신 | `externalId`는 **우리 공지 id**이자 멱등 키 |
| `deleteNotice(studyId, externalId)` | 공지 회수 | 삭제·비공개 전환·스터디 공지 해제가 모두 여기로 |

`LinearSolveTeamEventListener`가 학회원 승인 이벤트마다 부릅니다 ([EVENT.md](EVENT.md)):

| 호출 | 목적 | 비고 |
|---|---|---|
| `joinTeam(sub)` | 승인된 학회원을 HI-ARC 팀에 가입 | 팀은 **파트너 토큰 바인딩**이 정하므로 팀 식별자를 보내지 않습니다. 이미 팀원이면 역할·권한을 건드리지 않고 `created=false` 로 무변경 성공 — **재동기화가 안전**합니다. 식별자는 `sub` 전용이며 `oauthProvider == LINEARSOLVE` 인 회원만 보냅니다(레거시 GOOGLE 회원의 `oauthId` 는 Google sub 라 보내면 엉뚱한 사람이 편입됩니다) |

> **경로의 `studyId`는 우리 id가 아닙니다.** `createStudy` 응답으로 받은 LinearSolve의 `study_id`이며
> `Study.linearSolveStudyId`에 저장해 둡니다. 공지 경로도 같은 값을 씁니다.

> **공지는 하이아크가 원본입니다.** 단방향 push만 하고 LinearSolve에서 읽어오지 않습니다 — **조회 API가 없습니다.**
> 따라서 무엇이 올라가 있는지는 `Announcement`의 동기화 상태(`linear_solve_*` 컬럼)가 유일한 근거이고,
> LinearSolve 화면에서의 수정을 막는 팀 설정 토글이 전제 조건입니다 (`docs/linearsolve-study-sync/OPERATIONS.md`).

**재시도**: 두 리스너 모두 실패 시 예외를 던져 `event_publication` 미완료로 남기고 `EventRetryManager`의 재시도를
받습니다. 단 재시도해도 결과가 같은 오류(`LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH` 등)는 `LinearSolveRetryPolicy`가
걸러 내 무한 재제출을 막습니다 — 분류표는 [EVENT.md](EVENT.md) 「핸들러 멱등 규칙」 4번.

| 구성요소 | 역할 |
|---|---|
| `global/linearsolve/LinearSolvePartnerService` | **도메인이 쓰는 유일한 진입점**. 제약 검증·분할 병합·누락 핸들 처리·응답 스키마 검증 |
| `global/linearsolve/api/` | `@HttpExchange` 인터페이스 5종 (users · scoreboard · studies · notices · team). 도메인에서 직접 주입하지 마세요 |
| `global/linearsolve/support/` | `LinearSolveErrorHandler`(오류 변환), `LinearSolveRequestGuard`(사전 검증·청크), `LinearSolveRateLimitLogger`, `LinearSolveJsonMappers`(snake_case), `LinearSolveRetryPolicy`(재시도 가치 판정) |
| `global/config/LinearSolveClientConfig` | `@ImportHttpServices` 그룹 등록 + 토큰 인증 + 컨버터·에러 핸들러 배선 |

### 인증 — `client_credentials`

OIDC 로그인과 **별개의 자격증명**입니다 (`LINEARSOLVE_PARTNER_CLIENT_ID/SECRET`). 토큰은 1시간 만료이고 **refresh 토큰이 없어** 만료 시 재발급뿐입니다.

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
- **문제 식별자에 `boj_id`가 없습니다.** 매칭은 `id`(UUID) 기준 — BOJ 번호 의존 로직은 이식 불가
- 오류는 `{"error":{"code","message","detail"}}` → `ErrorStatus.LINEARSOLVE_*` (외부 장애는 502, 사전 검증 실패만 4xx).
  매핑은 **상태 코드가 아니라 봉투의 `code`를 먼저** 봅니다 — 같은 422에 `invalid_range`와 `invalid_request`가 함께 오기
  때문입니다. **4xx인데 본문이 봉투가 아니면**(예: HTML) 요청이 API에 닿지도 못한 것이라
  `LINEARSOLVE_ENDPOINT_UNAVAILABLE`로 넘기고 `Content-Type`·`Server` 헤더를 로그에 남깁니다
- **`[GOOGLE]` 접두사가 붙은 핸들은 파트너 API로 보내지 않습니다** (`LinearSolveHandles`). V14가 레거시 Google 회원의
  `linear_solve_handle`에 붙인 표식이며, 보내면 요청 **전체가 422로 거부**되어 같은 청크의 정상 핸들까지 함께 실패합니다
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

> `GET /users/?handles=`의 응답 형태 **명세 공백은 2026-08-26 dev 실측으로 해소**됐습니다(이슈 #189) —
> §4.2 solved-stats와 같은 봉투(`users` 핸들 맵 + `missing_handles`)이며, 초기 가정(`{"results": [...]}`)은
> 틀린 것으로 확인되어 교정했습니다. 명세서에는 아직 예시가 없으므로 LinearSolve에 문서화를 요청해 두세요.
> `PUT /studies/{id}/members/`의 요청 바디 스키마는 **v0.5.2에서 해소**됐습니다 — `{"groups": []}`로 전원 해제가
> 명시되어 기존 가정(`SyncStudyMembersRequest(groups)`)이 맞았음이 확인됐습니다.

> 참조 명세는 `docs/LinearSolve-Partner-API-개발명세서-초안-v0.5.2.md` (`/docs`는 gitignore 대상).
> v0.5.2가 §3.6 **팀 멤버 관리**(`POST`/`DELETE /api/partner/v1/team/members/`, 신규 스코프 `partner.members.write`)를
> 추가했고, **가입(`POST`)은 연동을 마쳤습니다** — 학회원 승인 이벤트가 `LinearSolveTeamEventListener` 를 거쳐
> `joinTeam(sub)` 을 부릅니다. **탈퇴·제명용 `DELETE` 는 아직 연동하지 않았습니다**(후속 이슈).
>
> 스코프는 명세서 §2 기준 **4종이 전부**이고 registration scope 목록에 모두 올라가 있습니다 —
> `partner.users.read` · `partner.scoreboard.read` · `partner.studies.write` · `partner.members.write`.
>
> ⚠️ 스코프를 늘릴 때는 **LinearSolve 가 우리 `client_id` 에 부여했는지 먼저 확인**하세요. 부여 전에 넣으면
> django-oauth-toolkit 이 토큰 발급 자체를 `invalid_scope` 로 거절해 **파트너 연동 전체가 죽습니다.**
> `partner.members.write` 는 이 순서 때문에 #173 에서 일부러 비워 뒀고, 그 사이 팀 가입 호출이
> `403 insufficient_scope` 로 실패했습니다. 부여 확인 후 #174 에서 채웠습니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [SCHEDULER.md](SCHEDULER.md) - 파트너 API 호출을 트리거하는 스케줄러·비동기 경로
- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - 환경변수 주입 방식
- `docs/linearsolve-partner/OPERATIONS.md` - 파트너 시크릿 수령·로테이션 절차 (gitignore 대상, 로컬 전용)
