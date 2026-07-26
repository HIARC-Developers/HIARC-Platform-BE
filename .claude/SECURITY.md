# SECURITY.md

이 문서는 HIARC-Platform-BE 프로젝트의 인증/인가 아키텍처를 설명합니다.

## 개요

- **로그인**: Google OAuth2 (유일한 프로바이더, scope는 `email`만)
- **세션**: 자체 발급 JWT를 **쿠키**로 전달 (Authorization 헤더 아님), stateless
- **Refresh Token**: Redis 저장 + RTR(회전) 방식
- **인가**: URL 레벨(`WebSecurityConfig`) + 메서드 레벨(`@PreAuthorize`)

관련 파일:

```
global/security/
├── UserPrincipal.java                    # UserDetails 구현
├── jwt/    JwtProvider, JwtService, JwtAuthenticationFilter, JwtExceptionFilter
├── oauth2/ CustomOAuth2UserService, CustomOAuth2User,
│           CustomOAuth2SuccessHandler, CustomOAuth2AuthorizationRequestResolver
└── cookie/ CookieProvider
global/config/WebSecurityConfig.java      # @Profile("!local")
global/config/LocalWebSecurityConfig.java # @Profile("local") — 전부 permitAll
global/redis/RefreshTokenRedisService.java
global/properties/JwtProperties.java, CookieProperties.java
```

> **OIDC 참고**: 외부 OIDC 프로바이더 연동은 설계 문서만 존재하며 **코드에는 구현되어 있지 않습니다**. 현재는 Google OAuth2 userinfo 흐름뿐입니다 (`application-security.yml`에 provider/issuer-uri 블록 없음).

---

## OAuth2 로그인 흐름

1. 프론트가 `/oauth2/authorization/google?target_url={frontend-domain}`으로 진입
2. `CustomOAuth2AuthorizationRequestResolver`가 `target_url` 파라미터를 OAuth `redirect_uri`에 부착해 왕복시킴
3. 로그인 성공 시 `CustomOAuth2UserService`(`extends DefaultOAuth2UserService`) →
   `MemberService.fetchOrCreateFromOAuth(oAuth2User)`:
   - `memberRepository.findByOauthId(sub)` 조회, 없으면 `Member.createGuestOf(...)` 생성 — 신규 회원은 **GUEST** 역할 + 빈 `Rating` 부여
4. `CustomOAuth2SuccessHandler.onAuthenticationSuccess`:
   - 자체 AT/RT 발급, 쿠키 2개를 Set-Cookie로 내려줌
   - `https://{target_url}/oauth/callback?needSignup={bool}`로 리다이렉트
   - `needSignup` = 현재 모집 중인 학기가 있고 아직 그 학기에 지원하지 않았을 때 true (`hiarc.official@gmail.com` 계정은 항상 false)

## JWT

`global/security/jwt/JwtProvider.java` — jjwt 0.11.5, **HS256** 대칭키 서명 (`jwt.secret-key` Base64 디코딩).

- **Access Token** 클레임: `sub`=memberId, `type=access`, `handle`, `memberRole`, `adminRole`, issuer `HI-ARC`. 만료 `jwt.access-token-exp-seconds` (기본 3600초)
- **Refresh Token** 클레임: `type=refresh`만. 만료 `jwt.refresh-token-exp-seconds` (기본 604800초 = 7일)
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

- **쿠키에서** access 토큰을 추출 (`JwtProvider.extractTokenFromHeader`가 있지만 실제로는 미사용)
- 클레임으로 `UserPrincipal(memberId, handle, "ROLE_"+memberRole, "ROLE_"+adminRole)` 구성 후 `SecurityContext`에 설정
- 토큰이 없거나 파싱 실패해도 **조용히 통과** — 접근 차단은 뒤의 인가 규칙이 담당
- 필터 순서: `jwtExceptionFilter` → `jwtAuthenticationFilter` → `UsernamePasswordAuthenticationFilter`

인증/인가 실패 응답은 `WebSecurityConfig`에 등록된 `AuthenticationEntryPoint`(401, `JWT_TOKEN_MISSING`)와 `AccessDeniedHandler`(403, `FORBIDDEN`)가 `ApiResponse` JSON으로 반환합니다.

### 토큰 재발급 (RTR)

`POST /auth/refresh` → `AuthService.refreshJwtAndRotate`: 쿠키의 RT를 Redis 저장값과 대조(`JwtService.isRefreshTokenValid`) 후 AT+RT 모두 재발급·회전합니다.

## 역할 (Role) 체계

`domain/common/role/MemberRole.java`:

```java
GUEST      // Google 로그인 완료, signup 미완료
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

1. **Google 로그인** → `GUEST` (email, oauthId만 보유)
2. **`POST /auth/signup`** (`domain/auth/application/AuthService.signup`):
   - 현재 모집 중인 학기가 있어야 함 (`RECRUITMENT_SEMESTER_NOT_IN_PROGRESS`)
   - solved.ac API로 BOJ 핸들이 **홍익대학교 소속**인지 검증 ([EXTERNAL.md](EXTERNAL.md))
   - 학번/핸들 중복 검사 후 회원 정보 저장, `completeSignup()`
   - `SemesterMember` 생성: 일반 지원자는 `PENDING_APPROVAL`, **군휴학(`MILITARY_LEAVE`)은 자동 승인** + 즉시 `REGULAR`
3. **관리자 승인** (`domain/recruitment/application/AdminRecruitmentService`):
   - `SemesterMember.updateApplicationStatusWithMemberRole(APPROVED)` → 연관 `Member`가 `REGULAR`로 승격
4. **학기 전환** 시 스케줄러가 전원 강등 후 해당 학기 `SemesterMember` 기록 기준으로 재승격 ([SCHEDULER.md](SCHEDULER.md))

`hiarc.official@gmail.com` 공식 계정은 needSignup 판정과 학기 롤오버 강등에서 하드코딩으로 제외됩니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [SCHEDULER.md](SCHEDULER.md) - 학기 롤오버 시 역할 재계산
- [EXCEPTION.md](EXCEPTION.md) - 인증 실패 응답 형식
- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - Redis 구성, 프로필별 쿠키 설정
