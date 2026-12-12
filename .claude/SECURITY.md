# SECURITY.md

이 문서는 HIARC-Platform-BE 프로젝트의 인증/인가 아키텍처를 설명합니다.

## 개요

- **로그인**: **solved.ac OAuth2** 인가 코드 방식 (유일한 프로바이더, OIDC 아님, scope `profile`, PKCE S256). #196 에서 LinearSolve OIDC 를 대체했습니다
- **신원**: 회원은 `member_v3`(`MemberV3`)이고 1차 키는 solved.ac 계정 번호(`solvedac_user_id`)입니다. 구 `member` 는 읽기 전용 `LegacyMember` 로 지난 기록 표시에만 씁니다
- **이메일**: provider가 주지 않으므로 **홍익대 이메일 인증**으로 별도 확보 (소속 검증도 겸함)
- **세션**: 자체 발급 JWT를 **쿠키**로 전달 (Authorization 헤더 아님), stateless
- **Refresh Token**: Redis 저장 + RTR(회전) 방식
- **인가**: URL 레벨(`WebSecurityConfig`) + 메서드 레벨(`@PreAuthorize`)

관련 파일:

```
global/security/
├── UserPrincipal.java                    # UserDetails 구현
├── jwt/    JwtProvider, JwtService, JwtAuthenticationFilter, JwtAuthenticationFailure
├── handler/ JsonAuthenticationEntryPoint, JsonAccessDeniedHandler
├── oauth2/ MemberPrincipal, SolvedAcOAuth2User, SolvedAcOAuth2UserService,
│           DiscardingOAuth2AuthorizedClientRepository,
│           CustomOAuth2SuccessHandler, CustomOAuth2AuthorizationRequestResolver,
│           CookieOAuth2AuthorizationRequestRepository
└── cookie/ CookieProvider
domain/member/application/MemberV3Service.java      # 로그인 회원 찾기·만들기 (조회·저장)
domain/member/domain/service/SolvedAcIdentityResolver.java  # 그 규칙 (@DomainService)
domain/auth/domain/service/HongikEmailPolicy.java   # 허용 도메인 정책
domain/auth/application/EmailVerificationService.java
global/mail/     MailSender, JavaMailSenderAdapter, EmailVerificationMailFactory
global/redis/    RefreshTokenRedisService, EmailVerificationRedisService
global/config/WebSecurityConfig.java      # @Profile("!local")
global/config/LocalWebSecurityConfig.java # @Profile("local") — 전부 permitAll
global/properties/JwtProperties.java, CookieProperties.java,
                  EmailVerificationProperties.java, OfficialAccountProperties.java
```

> **파트너 토큰은 별개 자격증명입니다**: LinearSolve 파트너 API(서버-투-서버) 호출에는 `client_credentials` 그랜트로 받은
> 토큰을 쓰며 자격증명은 `LINEARSOLVE_PARTNER_*` 입니다. 로그인과는 관계가 없습니다. 이 토큰은 사용자에게 귀속되지 않으므로
> `SecurityContextHolder` 기반 기본 배선을 쓰지 않고 **고정 principal**로 프로세스당 1개만 캐싱합니다 — 상세는
> [EXTERNAL.md](EXTERNAL.md) 6절. 파트너 provider 는 여전히 `LINEARSOLVE_OIDC_ISSUER_URI` discovery 로 토큰 엔드포인트를 찾으므로
> 파트너 연동을 지우는 LinearSolve 잔여 제거(#198)까지 이 변수를 지우지 마세요.
>
> **엔드포인트 설정 원칙**: 개별 endpoint 를 하드코딩하지 않고 discovery 로 해결하는 것이 기본입니다. **solved.ac 는 예외입니다** —
> OIDC 가 아니라 discovery 문서가 없으므로 `application-security.yml` 의 `provider.solvedac` 에 authorization·token·user-info
> URI 를 직접 적습니다. `redirect_uri`는 solved.ac 에 등록한 값과 **문자 단위로 같아야** 하므로 쿼리 파라미터를 덧붙이지 마세요
> (`{baseUrl}/login/oauth2/code/solvedac`).
>
> **사용자 토큰은 남기지 않습니다**: solved.ac 액세스·리프레시 토큰은 `/me` 한 번에만 쓰고 DB, Redis, 로그 어디에도 남기지 않습니다.
> 로그인 필터가 기본으로 토큰을 `OAuth2AuthorizedClientService` 에 넣으므로 `DiscardingOAuth2AuthorizedClientRepository` 로 막습니다.

---

## solved.ac 로그인 흐름

1. 프론트가 `/oauth2/authorization/solvedac?target_url={로그인 전 보던 전체 URL}`로 진입
   (오리진만 줘도 되고, 딥링크 복귀가 필요하면 경로·쿼리까지 그대로 넘깁니다)
2. `CustomOAuth2AuthorizationRequestResolver`가 PKCE(S256)를 붙여 인가 요청을 만들고,
   `CookieOAuth2AuthorizationRequestRepository`가 authorization request를 `oauth2_auth_request` 쿠키에,
   복귀 주소를 `oauth2_target_url` 쿠키에 **분리 저장**합니다 (세션이 STATELESS이므로 쿠키를 씀).
   `redirect_uri`는 **가공하지 않습니다** — 완전 일치 요구 때문입니다.
   복귀 주소는 저장 전에 퍼센트 인코딩합니다 — `,`·`;`는 URL에는 합법이지만 cookie-octet 위반이라
   인코딩하지 않으면 그런 딥링크 하나에 인가 시작이 500으로 죽습니다. 원문 512자를 넘으면 저장하지 않습니다.
3. 토큰 교환 뒤 `SolvedAcOAuth2UserService`가 `SolvedAcFacade.fetchMe(accessToken)`로 `GET /api/v4/me`를 불러
   계정 번호(`id`)와 핸들을 받고 `MemberV3Service.fetchOrCreateFromSolvedAc(...)`를 호출합니다.
   `/me`에도 앱 헤더 두 개가 필요해서 Spring 기본 `DefaultOAuth2UserService`는 쓰지 않습니다 (registration 의 `user-info-uri` 는 쓰이지 않음).
   solved.ac 호출이 실패하면(`SolvedAcException`) `OAuth2AuthenticationException`으로 바꿔 로그인 실패로 넘깁니다.
   기본 실패 처리라 API 서버의 `/login?error`로 리다이렉트됩니다 (동의 거부도 같은 경로).
4. `CustomOAuth2SuccessHandler.onAuthenticationSuccess`:
   - 자체 AT/RT 발급, 쿠키 2개를 Set-Cookie로 내려줌
   - `oauth2_target_url` 쿠키를 읽어 **오리진과 경로를 따로** 검증한 뒤
     `https://{origin}/oauth/callback?needSignup={bool}&needEmailVerification={bool}[&redirectPath={경로}]`로 리다이렉트
   - `needSignup` = 모집 중인 학기가 있고 아직 지원하지 않았을 때 true (공식 계정은 항상 false)
   - `needEmailVerification` = `emailVerifiedAt == null`

**복귀 주소 검증** — 오리진과 경로는 분리해서 다룹니다.

- **오리진**: 경로를 제거한 `scheme://host[:port]`만 **CORS와 동일한 허용목록**과 대조합니다.
  허용목록에 없으면 기본 오리진으로 폴백하고 warn 로그를 남깁니다(열린 리다이렉트 차단).
  경로를 붙인 채 비교하면 `https://evil.com/x.hiarc-official.com`이 와일드카드 패턴을 통과하므로,
  **경로는 허용목록 비교 문자열에 절대 넣지 않습니다**.
- **경로**: 오리진 판정과 무관한 별도 필드로만 다루며, 형식만 봅니다 — 선행 `/` 필수, `//`·`\`·`%2F`·`%5C` 거부.
  파서가 `//`를 정규화하지만 계약을 코드로 남겨 둡니다. 경로만 어긋나면 오리진은 살리고 경로만 버립니다.
- **인코딩**: `redirectPath`는 `UriUtils.encode`(= JS `encodeURIComponent`)로 인코딩합니다.
  `UriComponentsBuilder#encode`로는 부족합니다 — `/`와 `?`는 query에서 합법이라 남고, 딥링크 쿼리에 `&`가 있으면
  파라미터가 쪼개집니다. **프론트는 `decodeURIComponent`를 정확히 한 번** 적용한 뒤 클라이언트 라우팅하세요
  (두 번 디코딩하면 오픈 리다이렉트가 됩니다).
- 이 시점엔 AT/RT 쿠키가 이미 나갔으므로 어떤 실패에서도 **예외를 던지지 않습니다** — 던지면 사용자가
  "로그인은 됐지만 아무 데도 못 가는" 화면에 갇힙니다.

### 회원 찾기·만들기 (`MemberV3Service.fetchOrCreateFromSolvedAc`)

**1차 키는 solved.ac 계정 번호**입니다. 핸들은 바뀌거나 다른 사람에게 넘어갈 수 있어 식별자가 아닙니다.
규칙은 회원 두 명(같은 계정 번호의 회원, 같은 핸들을 쥔 다른 회원)을 함께 보는 판정이라 도메인 서비스
`SolvedAcIdentityResolver`(`@DomainService`, 리포지토리 없음)에 있고, 서비스는 조회와 저장만 합니다.

| 순서 | 조건 | 처리 |
|---|---|---|
| ① | 같은 핸들(대소문자 무시)을 다른 계정의 회원이 쥐고 있음 | 그 회원이 핸들을 바꿨고 새 사람이 옛 핸들을 가져간 경우다. 그 회원을 `releaseHandle(now)` (핸들 비우기 + `handle_stale_at` 기록) 하고 바로 `flush` |
| ② | 같은 계정 번호의 회원 존재 | `syncHandle` 로 solved.ac 가 지금 알려 준 핸들에 맞추고 `handle_stale_at` 을 비운다 (같은 값이면 UPDATE 가 나가지 않음) |
| ③ | 처음 보는 계정 | `MemberV3.createGuestOf(...)`로 GUEST 생성 (email은 null) |
| ④ | 구 `member` 로 이어 붙이기 | **하지 않습니다.** 기존 회원도 solved.ac 로 새로 가입합니다 |

①을 ②보다 먼저 하고 핸들 비우기를 바로 `flush` 합니다. `ux_member_v3_handle`(`lower(handle)` 유니크)은 문장마다 검사되므로,
비우는 UPDATE 가 새 핸들을 쓰는 문장보다 먼저 나가야 합니다. 이 순서는 `migrationTest`가 실제 PostgreSQL 에서 확인합니다.

## 홍익대 이메일 인증

provider가 이메일도 학교 소속도 주지 않으므로, 이 인증이 **두 역할을 모두 대신**합니다.

- **허용 도메인**: `mail.hongik.ac.kr`, `g.hongik.ac.kr` 두 개와 **완전 일치**할 때만 통과
  (`HongikEmailPolicy`). 루트 도메인·서브도메인·와일드카드는 허용하지 않습니다.
- **API**: `POST /auth/email/verification-codes` (발송, 202) →
  `POST /auth/email/verification-codes/verify` (검증, 200 — `MemberV3.email` + `emailVerifiedAt` 기록)
- **코드**: `SecureRandom` 6자리, Redis TTL 5분. 키는 전부 TTL 기반이라 정리 스케줄러가 없습니다.
- **무차별 대입 방어 4중**: 5분 TTL + 시도 5회 + 재발송 쿨다운 60초 + 일 10회 상한
- **발송은 동기**입니다 (SMTP 타임아웃 5초). 비동기면 "코드는 있는데 메일은 안 온" 상태가 조용히 묻힙니다.
  실패는 `EMAIL_SEND_FAILED`로 노출합니다.
- 코드는 `{정규화이메일}:{코드}`로 저장되어 **발급받은 주소와 다른 주소로는 검증되지 않습니다.**

## 가입 이어쓰기 (draft)

이메일 인증을 마치기 전에 이탈해도 입력값이 남아 있어야 합니다. 무엇이 어디에 남는지가 핵심입니다.

| 대상 | 저장 위치 | 이탈 후 생존 |
|---|---|---|
| 계정(`MemberV3` 행) | DB — 로그인 즉시 생성 (`fetchOrCreateFromSolvedAc`) | ✅ 영구 |
| 이메일 인증 **완료** | DB — `MemberV3.emailVerifiedAt` | ✅ 영구 (재인증 불필요) |
| 이메일 인증 **코드** | Redis `email:verify:*` | ⏳ 5분 TTL |
| 제출 전 가입 폼 | Redis `signup:draft:{memberId}` | ⏳ `signup-draft.ttl-days` (기본 30일) |

- **API**: `PUT/GET/DELETE /auth/signup/draft`. 요청 DTO(`SignupDraftRequest`)는 `SignupRequest`와 필드가 같지만
  **검증 애노테이션이 없습니다** — 부분 입력을 받는 게 목적이라 여기서 필수값을 요구하면 중간 저장이 불가능합니다.
  값의 유효성은 최종 제출 시점에 `SignupRequest`가 판정합니다.
- **왜 DB가 아니라 Redis인가**: 스키마 마이그레이션 회피만이 아닙니다. 아직 검증되지 않은 학번을 `member` 테이블에
  올려 두면 `AuthService.signup`의 학번 중복 검사가 **남의 가입을 막습니다**. draft는 제출 전까지 도메인 밖에 둡니다.
- 복원할 수 없는 payload(스키마 변경 등)는 **없는 것으로 취급**합니다. 예외를 던지면 가입 화면 진입 자체가 막힙니다.
- 가입이 확정되면 draft를 지웁니다. 트랜잭션이 뒤에서 롤백되면 Redis 삭제는 되돌아오지 않지만, 그 경우
  draft가 남는 쪽이 사용자 입력을 지키는 방향이라 보상 로직을 두지 않습니다.

**단계 판정은 `GET /auth/me`**가 담당합니다 — `needEmailVerification`, `isSignupCompleted`, `hasSignupDraft`.
이 값들이 없으면 OAuth 콜백 쿼리로 한 번 받은 뒤 AT 쿠키만 들고 SPA에 재진입한 사용자가 자신이 어느 단계인지
알 수 없어 이어서 작성할 수 없습니다.

> **이전 학기 회원의 재가입**: `MemberV3`는 학기와 무관한 영속 엔티티이고 학기별 소속만 `SemesterMemberV3`로 분리됩니다.
> 중복 신청 검사가 **현재 모집 학기로만 스코프**되므로 과거 학기 이력이 있어도 신규 학기 신청이 통과하며,
> 기존 행을 그대로 재사용하고 새 `SemesterMemberV3`만 추가합니다. 폼 프리필은
> `GET /members/my-signup-info`를 쓰세요(설문 4개 필드는 미포함 — 매 학기 다시 받습니다).
>
> **solved.ac 전환 전 회원**은 예외입니다. 구 `member` 와 이어 붙이지 않으므로 처음부터 다시 가입합니다.

## JWT

`global/security/jwt/JwtProvider.java` — jjwt 0.13.0(gson 직렬화), **HS256** 대칭키 서명 (`jwt.secret-key` Base64 디코딩).
서명 키 환경변수는 전환 전과 같은 `JWT_SECRET_KEY` 입니다. 그래서 전환 전 토큰도 서명 검증은 통과합니다.
#196 부터 발급하는 토큰에는 `memberTable=member_v3` 클레임을 넣고, 이 클레임이 없는 토큰은 받지 않습니다
(`JwtProvider.isMemberV3Token`). 전환 전 access 쿠키로 인증이 필요한 API를 부르면 401(`AUTH4002`)입니다.
`POST /auth/refresh` 도 `/auth/**` 인가 규칙상 유효한 access 토큰이 있어야 들어오므로, 전환 전 사용자의 재발급 요청은 서비스까지 가지 않고
401(`AUTH4002`, 전환 전 access 쿠키가 남아 있을 때)이나 401(`AUTH4008`, access 쿠키가 만료돼 없을 때)로 끝납니다.
`JwtService` 의 refresh 클레임 검사(`AUTH4001`)는 그 뒤의 방어선입니다. 어느 쪽이든 다시 로그인하게 됩니다.
필터가 역할 클레임을 DB 조회 없이 그대로 믿으므로 번호 대역만으로는 부족해 클레임으로 막습니다. `member_v3` 번호는 1,000,000부터 시작해
구 `member` 번호와 겹치지 않습니다.

- **Access Token** 클레임: `sub`=memberId(`member_v3_id`), `type=access`, `memberTable=member_v3`, `handle`, `memberRole`, `adminRole`, issuer `HI-ARC`. 만료 `jwt.access-token-exp-seconds` (기본 3600초)
- **Refresh Token** 클레임: `type=refresh`, `memberTable=member_v3`. 만료 `jwt.refresh-token-exp-seconds` (기본 604800초 = 7일)
- `JwtService.createRefreshToken`은 발급과 동시에 Redis에 저장 (`RefreshTokenRedisService`: key=memberId, TTL=RT 만료시간)

### 쿠키 (CookieProvider)

| | Access | Refresh |
|---|---|---|
| 쿠키명 | `cookie.access-cookie-name` (prod: `access`, test: `test-access`) | prod: `refresh`, test: `test-refresh` |
| path | `/` | `/auth/refresh` (재발급 엔드포인트에만 전송됨) |
| 속성 | `Secure` + `HttpOnly` + `SameSite=None`, domain은 `cookie.domain` 프로퍼티 | 동일 |

로그아웃은 maxAge=0 쿠키로 만료시키고 Redis의 RT를 삭제합니다.

### 인증 필터

`JwtAuthenticationFilter`(`OncePerRequestFilter`):

- **쿠키에서** access 토큰을 추출하고 `type=access`·`memberTable=member_v3` 클레임을 검증 (refresh 토큰을 access 쿠키에 실은 우회와 전환 전 토큰 차단)
- 클레임으로 `UserPrincipal(memberId, handle, "ROLE_"+memberRole, "ROLE_"+adminRole)` 구성 후 `SecurityContext`에 설정
- 토큰이 없거나 무효해도 **조용히 통과** — 접근 차단은 뒤의 인가 규칙이 담당. 단 실패 사유(만료/형식/서명 등)를
  `JwtAuthenticationFailure`로 request attribute에 기록해, 401 응답 시점에 코드가 세분화되게 한다
- 필터 순서: `jwtAuthenticationFilter` → `UsernamePasswordAuthenticationFilter`

인증/인가 실패 응답은 `global/security/handler/`의 `JsonAuthenticationEntryPoint`(401 — attribute의 실패 사유를 읽어
만료 `AUTH4003`·형식 `AUTH4005`·서명 `AUTH4007` 등으로 세분화, 기록이 없으면 누락 `AUTH4008`)와
`JsonAccessDeniedHandler`(403, `FORBIDDEN`)가 `ApiResponse` JSON으로 반환합니다. 메서드 시큐리티(`@PreAuthorize`) 실패는
`GlobalExceptionHandler`가 처리하며, 익명 사용자면 403 대신 401로 응답합니다 ([EXCEPTION.md](EXCEPTION.md) §401/403 규율).

### 토큰 재발급 (RTR)

`POST /auth/refresh` → `AuthService.refreshJwtAndRotate`: 쿠키의 RT를 `JwtService.getClaimsFromRefreshToken`으로 파싱(만료 → 401 `AUTH4004`, 무효/타입 불일치/`memberTable` 클레임 없음 → 401 `AUTH4001`)하고 Redis 저장값과 대조(`JwtService.isRefreshTokenValid`) 후 AT+RT 모두 재발급·회전합니다.
이 경로는 `/auth/**` 아래라 **유효한 access 토큰이 있어야** 들어옵니다(역할 표 참고). access 쿠키가 만료돼 사라진 뒤의 재발급 요청은
서비스에 닿기 전에 401 `AUTH4008` 이 됩니다. #196 이전부터 이렇게 동작했습니다.

## 역할 (Role) 체계

`domain/common/role/MemberRole.java`:

```java
GUEST      // solved.ac 로그인 완료, 이메일 인증·signup 미완료
ASSOCIATE  // signup 완료 (준회원)
REGULAR    // 학회 가입 승인 완료 (학회원)
ADMIN      // 관리자
```

`domain/common/role/AdminRole.java`: `PRESIDENT`, `VICE_PRESIDENT`, `SECRETARY`, `STAFF`, `NONE` (운영진 직책)

두 역할 모두 JWT 클레임에 담겨 `ROLE_` 접두사 권한이 됩니다. 학기가 바뀌면 스케줄러가 역할을 재계산합니다 ([SCHEDULER.md](SCHEDULER.md) 참고).

## URL 인가 규칙 (WebSecurityConfig)

`@Profile("!local")`, `@EnableWebSecurity @EnableMethodSecurity`. CSRF/formLogin/httpBasic 비활성, stateless.

| 경로 | 규칙 |
|------|------|
| `OPTIONS /**`, Swagger, `/oauth2/**`, `/login/**` | permitAll |
| `/admin/**` | `hasRole("ADMIN")` |
| `/auth/**`, `/recruitment/**`, `/members/my-signup-info` | GUEST, ASSOCIATE, REGULAR, ADMIN |
| `/members/me/**` | ASSOCIATE, REGULAR, ADMIN |
| `/members/**` | REGULAR, ADMIN |
| `/awards` (조회) | permitAll / `/awards/**` 나머지는 역할별 세분화 |
| `/announcements/**`, `/rating/**`, `/schedule/**`, `/semesters/**`, `/studies/**` | permitAll — **`/studies/**`는 메서드 레벨 `@PreAuthorize`가 실질 방어선** |
| 그 외 | authenticated |

CORS: `localhost:3000/5173`, `https://hiarc-official.com`, `https://*.hiarc-official.com` 허용, `allowCredentials=true`, `Set-Cookie` 노출.

`LocalWebSecurityConfig`(`@Profile("local")`)는 모든 요청 permitAll — 로컬에서는 인증 없이 API를 호출할 수 있지만 `MemberUtil.getCurrentMember()`가 빈 Optional을 반환하는 점에 주의하세요.

## 가입 → 승인 라이프사이클

전체 흐름은 **`GUEST` → (이메일 인증 + signup) → `ASSOCIATE` → 승인 → `REGULAR`** 입니다.

1. **solved.ac 로그인** → `GUEST` (`solvedac_user_id`, solved.ac 핸들 보유. **email은 null**)
2. **이메일 인증** → `MemberV3.email` + `emailVerifiedAt` 기록 (위 절 참고)
3. **`POST /auth/signup`** (`domain/auth/application/AuthService.signup`):
   - 현재 모집 중인 학기가 있어야 함 (`RECRUITMENT_SEMESTER_NOT_IN_PROGRESS`)
   - **`emailVerifiedAt == null`이면 `EMAIL_NOT_VERIFIED`로 차단** — solved.ac 소속 검증을 대체하는 관문입니다
   - 요청에 핸들이 **없습니다**. 핸들은 로그인 시점에 solved.ac 에서 받아 확정됩니다
   - 학번 중복 검사 후 회원 정보 저장, `completeSignup()`
   - `SemesterMemberV3` 생성: 일반 지원자는 `PENDING_APPROVAL`, **군휴학(`MILITARY_LEAVE`)은 자동 승인** + 즉시 `REGULAR`
4. **관리자 승인** (`domain/recruitment/application/AdminRecruitmentService`):
   - `SemesterMemberV3.updateApplicationStatus(APPROVED)` + 명시적 save → 이벤트 발행 → `SemesterEventHandler`가 `REGULAR`를 파생
5. **학기 전환** 시 스케줄러가 전원 강등 후 해당 학기 `SemesterMemberV3` 기록 기준으로 재승격 ([SCHEDULER.md](SCHEDULER.md))

### 등급은 항상 파생값입니다

`MemberRole`은 어디서도 직접 지정하지 않고 `MemberRolePolicy.derive(adminRole, applicationStatus)` 한 곳에서만
계산됩니다 (`domain/member/domain/service/`):

| adminRole | applicationStatus | 결과 |
|---|---|---|
| NONE 아님 | (무관) | `ADMIN` |
| NONE | `APPROVED` | `REGULAR` |
| NONE | 그 외 | `ASSOCIATE` |

등급을 바꾸는 4개 경로 — **관리자 임명/변경/해제**(`AdminMemberService`), **가입 승인**(`AdminRecruitmentService`),
**학기 롤오버**(`SemesterRolloverScheduler`), **스터디장 자동 승급**(`AdminStudyService`) — 는 모두
`SemesterMemberV3`만 기록하고 도메인 이벤트를 발행하며, `MemberV3` 반영은 `SemesterEventHandler`가 전담합니다.
따라서 **API 응답 직후가 아니라 수 초 내에 반영되는 최종 일관성**입니다 ([EVENT.md](EVENT.md)).

예외 2가지:
- **군휴학 자동 승인**(`AuthService.signup`) — 사용자가 응답에서 즉시 결과를 봐야 하는 동기 흐름이라 이벤트를
  타지 않되, 등급 계산은 동일하게 `MemberRolePolicy`를 거칩니다.
- **회원 탈퇴**(`AdminMemberService.withdrawMember`) — `SemesterMemberV3`(APPROVED 유지)와 **의도적으로 어긋나는**
  명령이므로 정책을 적용하지 않고 `ASSOCIATE`로 직접 강등합니다.

공식 계정은 needSignup 판정과 학기 롤오버 강등에서 제외됩니다. 판정 축은 **`hiarc.official-account.solvedac-user-id`
프로퍼티(solved.ac 계정 번호, `Long`)** 이고, 판정은 `MemberV3.isOfficialAccount(Long)` 한 곳에서 하며 설정값은 호출하는 쪽이 읽어 넘깁니다.
핸들은 바뀌거나 남에게 넘어갈 수 있어 쓰지 않습니다. 환경변수 `HIARC_OFFICIAL_SOLVEDAC_USER_ID`가 비어 있으면 `null`로 묶여
공식 계정이 없는 것으로 보고 기동은 막지 않습니다. 값이 틀리면 롤오버 때 공식 계정도 강등되므로 주입을 확인하세요.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [SCHEDULER.md](SCHEDULER.md) - 학기 롤오버 시 역할 재계산
- [EXCEPTION.md](EXCEPTION.md) - 인증 실패 응답 형식
- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - Redis 구성, 프로필별 쿠키 설정
